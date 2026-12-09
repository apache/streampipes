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
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatasetSinkRetargetingTest {

  private static final String DATASET_ID = "dataset-id";

  @Test
  void editingTheNameOfABoundSinkClearsTheBinding() {
    var stored = pipeline(datasetSink("sink-1", "machine", DATASET_ID));
    var updated = pipeline(datasetSink("sink-1", "other machine", DATASET_ID));

    DatasetSinkRetargeting.unbindRetargetedSinks(stored, updated);

    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(updated.getActions().get(0)));
    assertEquals(Optional.of("other machine"), DatasetSinkBinding.getDatasetName(updated.getActions().get(0)));
  }

  @Test
  void unchangedNameKeepsTheBinding() {
    var stored = pipeline(datasetSink("sink-1", "machine", DATASET_ID));
    var updated = pipeline(datasetSink("sink-1", "machine", DATASET_ID));

    DatasetSinkRetargeting.unbindRetargetedSinks(stored, updated);

    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(updated.getActions().get(0)));
  }

  @Test
  void unchangedNameKeepsTheBindingEvenIfTheDatasetWasRenamedMeanwhile() {
    var stored = pipeline(datasetSink("sink-1", "name before rename", DATASET_ID));
    var updated = pipeline(datasetSink("sink-1", "name before rename", DATASET_ID));

    DatasetSinkRetargeting.unbindRetargetedSinks(stored, updated);

    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(updated.getActions().get(0)));
  }

  @Test
  void onlyTheEditedSinkIsUnbound() {
    var stored = pipeline(
        datasetSink("sink-1", "machine", DATASET_ID), datasetSink("sink-2", "robot", "robot-id"));
    var updated = pipeline(
        datasetSink("sink-1", "machine", DATASET_ID), datasetSink("sink-2", "robot 2", "robot-id"));

    DatasetSinkRetargeting.unbindRetargetedSinks(stored, updated);

    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(updated.getActions().get(0)));
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(updated.getActions().get(1)));
  }

  @Test
  void sinkThatIsNewInThePipelineKeepsWhatItCarries() {
    var stored = pipeline(datasetSink("sink-1", "machine", DATASET_ID));
    var updated = pipeline(datasetSink("sink-2", "other machine", DATASET_ID));

    DatasetSinkRetargeting.unbindRetargetedSinks(stored, updated);

    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(updated.getActions().get(0)));
  }

  @Test
  void otherSinksAreIgnored() {
    var storedSink = datasetSink("sink-1", "machine", DATASET_ID);
    storedSink.setAppId("org.apache.streampipes.sinks.other");
    var updatedSink = datasetSink("sink-1", "other machine", DATASET_ID);
    updatedSink.setAppId("org.apache.streampipes.sinks.other");

    DatasetSinkRetargeting.unbindRetargetedSinks(pipeline(storedSink), pipeline(updatedSink));

    assertEquals(DATASET_ID, ((FreeTextStaticProperty) updatedSink.getStaticProperties().get(1)).getValue());
  }

  @Test
  void copiedPipelineKeepsTheBindingOfItsSink() {
    var copy = pipeline(datasetSink("sink-copy", "machine", DATASET_ID));

    DatasetSinkRetargeting.unbindRetargetedSinks(copy, storageWith(dataset(DATASET_ID, "machine")));

    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(copy.getActions().get(0)));
  }

  @Test
  void copiedPipelineLosesTheBindingOfASinkWhoseNameWasEdited() {
    var copy = pipeline(datasetSink("sink-copy", "other machine", DATASET_ID));

    DatasetSinkRetargeting.unbindRetargetedSinks(copy, storageWith(dataset(DATASET_ID, "machine")));

    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(copy.getActions().get(0)));
    assertEquals(Optional.of("other machine"), DatasetSinkBinding.getDatasetName(copy.getActions().get(0)));
  }

  @Test
  void newPipelineKeepsABindingToAnUnknownDatasetUntilItIsStarted() {
    var imported = pipeline(datasetSink("sink-1", "machine", "unknown-id"));

    DatasetSinkRetargeting.unbindRetargetedSinks(imported, mock(IDatasetMetadataStorage.class));

    assertEquals(Optional.of("unknown-id"), DatasetSinkBinding.getDatasetId(imported.getActions().get(0)));
  }

  private IDatasetMetadataStorage storageWith(DatasetMetadata dataset) {
    var storage = mock(IDatasetMetadataStorage.class);
    when(storage.getElementById(dataset.getElementId())).thenReturn(dataset);
    return storage;
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }

  private Pipeline pipeline(DataSinkInvocation... sinks) {
    var pipeline = new Pipeline();
    pipeline.setActions(List.of(sinks));
    return pipeline;
  }

  private DataSinkInvocation datasetSink(String elementId, String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setElementId(elementId);
    sink.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name));
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId));
    sink.setStaticProperties(properties);
    return sink;
  }
}
