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
import org.apache.streampipes.resource.management.DatasetSinkResolver;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MeasurementUpdateUtilsTest {

  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);

  @Test
  void boundSinkResolvesToTheCurrentNameOfItsDataset() {
    var dataset = new DatasetMetadata();
    dataset.setElementId("dataset-id");
    dataset.setMeasureName("renamed");
    when(datasetStorage.getElementById("dataset-id")).thenReturn(dataset);

    var name = MeasurementUpdateUtils.resolveDatasetName(sink("old name", "dataset-id"), datasetStorage);

    assertEquals(Optional.of("renamed"), name);
  }

  @Test
  void unboundSinkResolvesToItsText() {
    assertEquals(
        Optional.of("machine"), MeasurementUpdateUtils.resolveDatasetName(sink("machine", null), datasetStorage));
  }

  @Test
  void boundSinkWhoseDatasetWasDeletedResolvesToItsText() {
    assertEquals(
        Optional.of("machine"),
        MeasurementUpdateUtils.resolveDatasetName(sink("machine", "deleted-id"), datasetStorage));
  }

  @Test
  void boundSinkResolvesToItsDatasetAndIgnoresItsText() {
    var dataset = dataset("dataset-id", "renamed");
    when(datasetStorage.getElementById("dataset-id")).thenReturn(dataset);
    when(datasetStorage.getByMeasureName("old name")).thenReturn(dataset("other-id", "old name"));

    assertEquals(
        Optional.of(dataset), DatasetSinkResolver.resolveDataset(sink("old name", "dataset-id"), datasetStorage));
  }

  @Test
  void unboundSinkResolvesToTheDatasetWithItsText() {
    var dataset = dataset("dataset-id", "machine");
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset);

    assertEquals(Optional.of(dataset), DatasetSinkResolver.resolveDataset(sink("machine", null), datasetStorage));
    assertEquals(Optional.empty(), DatasetSinkResolver.resolveDataset(sink("unknown", null), datasetStorage));
  }

  @Test
  void resolvesTheDatasetsOfAllDatasetSinksOfAPipeline() {
    var machine = dataset("machine-id", "machine");
    var robot = dataset("robot-id", "robot");
    when(datasetStorage.getByMeasureName("machine")).thenReturn(machine);
    when(datasetStorage.getElementById("robot-id")).thenReturn(robot);
    var otherSink = new DataSinkInvocation();
    otherSink.setAppId("org.apache.streampipes.sinks.other");
    var pipeline = new Pipeline();
    pipeline.setActions(List.of(sink("machine", null), otherSink, sink("old name", "robot-id"), sink("new", null)));

    assertEquals(List.of(machine, robot), MeasurementUpdateUtils.resolveDatasets(pipeline, datasetStorage));
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }

  private DataSinkInvocation sink(String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStaticProperties(List.of(
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name),
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId)));
    return sink;
  }
}
