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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.DatasetSinkResolver;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.core.base.impl.AbstractRestResource;
import org.apache.streampipes.rest.security.AuthConstants;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v3/datalake/pipelines")
public class PersistedDataStreamResource extends AbstractRestResource {

  private final SpResourceManager resourceManager;

  public PersistedDataStreamResource(SpResourceManager resourceManager) {
    this.resourceManager = resourceManager;
  }

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_READ_DATASET_PRIVILEGE)
  @PostFilter("hasPermission(filterObject.pipelineId, 'READ') and hasPermission(filterObject.elementId, 'READ')")
  @Operation(summary = "List dataset-producing pipelines",
             description = "Returns, for each dataset sink visible to the current user, the pipeline identifier and "
                 + "name, the event schema of the sink and the identifier and current name of the dataset it "
                 + "writes to. Sinks whose dataset does not exist yet are omitted.",
             tags = {"Data Lake"})
  public List<DatasetMetadata> getPersistedDataStreams() {
    var datasetStorage = resourceManager.manageDataLakeMeasures().getDb();
    var persistedDataStreams = new ArrayList<DatasetMetadata>();
    resourceManager.managePipelines().getDb().findAll().forEach(pipeline ->
        DatasetSinkBinding.datasetSinks(pipeline).forEach(sink ->
            DatasetSinkResolver.resolveDataset(sink, datasetStorage)
                .ifPresent(dataset -> persistedDataStreams.add(convert(pipeline, sink, dataset)))));
    return persistedDataStreams;
  }

  private DatasetMetadata convert(Pipeline pipeline, DataSinkInvocation sink, DatasetMetadata dataset) {
    DatasetMetadata measure = new DatasetMetadata();
    measure.setEventSchema(sink.getInputStreams().get(0).getEventSchema());
    measure.setPipelineId(pipeline.getPipelineId());
    measure.setPipelineName(pipeline.getName());
    measure.setElementId(dataset.getElementId());
    measure.setMeasureName(dataset.getMeasureName());
    return measure;
  }

}
