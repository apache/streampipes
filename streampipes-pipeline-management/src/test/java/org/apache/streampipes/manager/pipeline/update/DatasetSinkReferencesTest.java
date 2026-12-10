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

package org.apache.streampipes.manager.pipeline.update;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatasetSinkReferencesTest {

  private final IPipelineStorage pipelineStorage = mock(IPipelineStorage.class);
  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final DatasetSinkReferences references = new DatasetSinkReferences(pipelineStorage, datasetStorage);
  private final DatasetMetadata dataset = dataset("dataset-id", "machine");

  @BeforeEach
  void setUp() {
    when(datasetStorage.getElementById("dataset-id")).thenReturn(dataset);
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset);
  }

  @Test
  void bindsSinkThatReferencesTheDatasetOnlyByName() {
    var sink = sink("machine", null);
    var pipeline = storedPipeline(sink);

    references.updateDatasetReferences(dataset);

    assertReference(sink, "machine", "dataset-id");
    verify(pipelineStorage).updateElement(pipeline);
  }

  @Test
  void bindsSinkWhoseBoundDatasetNoLongerExistsAndWhoseNameIsTheDatasetName() {
    var sink = sink(" machine ", "deleted-id");
    storedPipeline(sink);

    references.updateDatasetReferences(dataset);

    assertReference(sink, "machine", "dataset-id");
  }

  @Test
  void writesTheNewNameIntoBoundSinkAfterARename() {
    var sink = sink("machine", "dataset-id");
    var pipeline = storedPipeline(sink);
    var renamed = dataset("dataset-id", "renamed");
    when(datasetStorage.getElementById("dataset-id")).thenReturn(renamed);

    references.updateDatasetReferences(renamed);

    assertReference(sink, "renamed", "dataset-id");
    verify(pipelineStorage).updateElement(pipeline);
  }

  @Test
  void leavesSinksOfOtherDatasetsAndUpToDateSinksUntouched() {
    var other = dataset("other-id", "robot");
    when(datasetStorage.getElementById("other-id")).thenReturn(other);
    var boundToOther = sink("machine", "other-id");
    var otherName = sink("robot", null);
    var upToDate = sink("machine", "dataset-id");
    storedPipeline(boundToOther, otherName, upToDate);

    references.updateDatasetReferences(dataset);

    assertReference(boundToOther, "machine", "other-id");
    assertReference(otherName, "robot", null);
    verify(pipelineStorage, never()).updateElement(any());
  }

  @Test
  void boundUpdateWritesTheNewNameIntoSinksBoundToTheDataset() {
    var sink = sink("machine", "dataset-id");
    var pipeline = storedPipeline(sink);

    references.updateBoundDatasetReferences(dataset("dataset-id", "renamed"));

    assertReference(sink, "renamed", "dataset-id");
    verify(pipelineStorage).updateElement(pipeline);
  }

  @Test
  void boundUpdateLeavesSinksThatOnlyCarryTheNameOfTheDataset() {
    var unbound = sink("machine", null);
    var boundToDeletedDataset = sink("machine", "deleted-id");
    storedPipeline(unbound, boundToDeletedDataset);

    references.updateBoundDatasetReferences(dataset);

    assertReference(unbound, "machine", null);
    assertReference(boundToDeletedDataset, "machine", "deleted-id");
    verify(pipelineStorage, never()).updateElement(any());
  }

  private void assertReference(DataSinkInvocation sink, String expectedName, String expectedDatasetId) {
    assertEquals(Optional.of(expectedName), DatasetSinkBinding.getDatasetName(sink));
    assertEquals(Optional.ofNullable(expectedDatasetId), DatasetSinkBinding.getDatasetId(sink));
  }

  private Pipeline storedPipeline(DataSinkInvocation... sinks) {
    var pipeline = new Pipeline();
    pipeline.setActions(List.of(sinks));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));
    return pipeline;
  }

  private DataSinkInvocation sink(String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStaticProperties(new ArrayList<>(List.of(
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name),
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId))));
    return sink;
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
