/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package org.apache.streampipes.rest.impl.dataset;

import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.resource.management.DatasetMetadataResourceManager;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PersistedDataStreamResourceTest {

  @Test
  void onlyCollectionLookupIsMapped() throws Exception {
    try (var context = new StaticWebApplicationContext()) {
      context.getBeanFactory().registerSingleton("resource", new PersistedDataStreamResource(null));
      context.refresh();
      var mappings = new RequestMappingHandlerMapping();
      mappings.setApplicationContext(context);
      mappings.afterPropertiesSet();

      assertNotNull(mappings.getHandler(new MockHttpServletRequest("GET", "/api/v3/datalake/pipelines")));
      assertNull(mappings.getHandler(new MockHttpServletRequest("GET", "/api/v3/datalake/pipelines/pipeline/measure")));
    }
  }

  @Test
  void filtersOnThePipelineAndOnTheElementIdOfTheDataset() throws Exception {
    var annotation = PersistedDataStreamResource.class
        .getMethod("getPersistedDataStreams")
        .getAnnotation(PostFilter.class);

    assertEquals(
        "hasPermission(filterObject.pipelineId, 'READ') and hasPermission(filterObject.elementId, 'READ')",
        annotation.value());
  }

  @Test
  void returnsTheDatasetOfEachDatasetSinkWithItsElementIdAndCurrentName() {
    var schema = new EventSchema();
    var resource = resource(
        List.of(dataset("dataset-id", "renamed"), dataset("other-id", "machine")),
        List.of(
            pipeline("pipeline-1", "Bound", sink("old name", "dataset-id", schema)),
            pipeline("pipeline-2", "By name", sink("machine", null, schema))));

    var result = resource.getPersistedDataStreams();

    assertEquals(2, result.size());
    assertEquals("pipeline-1", result.get(0).getPipelineId());
    assertEquals("Bound", result.get(0).getPipelineName());
    assertEquals("dataset-id", result.get(0).getElementId());
    assertEquals("renamed", result.get(0).getMeasureName());
    assertSame(schema, result.get(0).getEventSchema());
    assertEquals("pipeline-2", result.get(1).getPipelineId());
    assertEquals("other-id", result.get(1).getElementId());
    assertEquals("machine", result.get(1).getMeasureName());
  }

  @Test
  void omitsSinksWhoseDatasetDoesNotExist() {
    var resource = resource(
        List.of(dataset("dataset-id", "machine")),
        List.of(
            pipeline("pipeline-1", "Not started yet", sink("new dataset", null, new EventSchema())),
            pipeline("pipeline-2", "Dataset deleted", sink("deleted dataset", "deleted-id", new EventSchema())),
            pipeline("pipeline-3", "Legacy sanitized name", sink("machine?", null, new EventSchema()))));

    assertTrue(resource.getPersistedDataStreams().isEmpty());
  }

  private PersistedDataStreamResource resource(List<DatasetMetadata> datasets, List<Pipeline> pipelines) {
    var resourceManager = mock(SpResourceManager.class);
    var datasetManager = mock(DatasetMetadataResourceManager.class);
    var pipelineManager = mock(PipelineResourceManager.class);
    var datasetStorage = mock(IDatasetMetadataStorage.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    when(resourceManager.manageDataLakeMeasures()).thenReturn(datasetManager);
    when(resourceManager.managePipelines()).thenReturn(pipelineManager);
    when(datasetManager.getDb()).thenReturn(datasetStorage);
    when(pipelineManager.getDb()).thenReturn(pipelineStorage);
    datasets.forEach(dataset -> {
      when(datasetStorage.getElementById(dataset.getElementId())).thenReturn(dataset);
      when(datasetStorage.getByMeasureName(dataset.getMeasureName())).thenReturn(dataset);
    });
    when(pipelineStorage.findAll()).thenReturn(pipelines);
    return new PersistedDataStreamResource(resourceManager);
  }

  private Pipeline pipeline(String pipelineId, String name, DataSinkInvocation sink) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId(pipelineId);
    pipeline.setName(name);
    pipeline.setActions(List.of(sink));
    return pipeline;
  }

  private DataSinkInvocation sink(String name, String datasetId, EventSchema schema) {
    var stream = new SpDataStream();
    stream.setEventSchema(schema);
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setInputStreams(List.of(stream));
    sink.setStaticProperties(List.of(
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name),
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId)));
    return sink;
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
