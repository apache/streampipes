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

package org.apache.streampipes.service.core.migrations.v099;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlignDatasetSinkNamesMigrationTest {

  private IPipelineStorage pipelineStorage;
  private IDatasetMetadataStorage datasetStorage;
  private AlignDatasetSinkNamesMigration migration;

  @BeforeEach
  void setUp() {
    pipelineStorage = mock(IPipelineStorage.class);
    datasetStorage = mock(IDatasetMetadataStorage.class);
    migration = new AlignDatasetSinkNamesMigration(
        pipelineStorage, datasetStorage, name -> name.replace("?", "_"));
  }

  @Test
  void rewritesSinkNameToTheDatasetThatWasCreatedUnderTheSanitizedName() throws IOException {
    var pipeline = pipeline("pipeline-1", legacySink("a?b"));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("a_b")));

    assertTrue(migration.shouldExecute());
    migration.executeMigration();

    assertEquals(Optional.of("a_b"), DatasetSinkBinding.getDatasetName(pipeline.getActions().get(0)));
    verify(pipelineStorage).updateElement(pipeline);
  }

  @Test
  void secondRunFindsNothingToDo() throws IOException {
    var pipeline = pipeline("pipeline-1", legacySink("a?b"));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("a_b")));

    migration.executeMigration();

    assertFalse(migration.shouldExecute());
  }

  @Test
  void keepsSinkWhoseNameMatchesADatasetExactly() throws IOException {
    var pipeline = pipeline("pipeline-1", legacySink("a?b"));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("a?b"), dataset("a_b")));

    assertFalse(migration.shouldExecute());
    migration.executeMigration();

    assertEquals(Optional.of("a?b"), DatasetSinkBinding.getDatasetName(pipeline.getActions().get(0)));
    verify(pipelineStorage, never()).updateElement(any());
  }

  @Test
  void keepsSinkWithoutAnyDataset() throws IOException {
    var pipeline = pipeline("pipeline-1", legacySink("a?b"));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("other")));

    assertFalse(migration.shouldExecute());
    migration.executeMigration();

    assertEquals(Optional.of("a?b"), DatasetSinkBinding.getDatasetName(pipeline.getActions().get(0)));
    verify(pipelineStorage, never()).updateElement(any());
  }

  @Test
  void keepsBoundSinksAndOtherSinks() {
    var otherSink = legacySink("a?b");
    otherSink.setAppId("org.apache.streampipes.sinks.other");
    when(pipelineStorage.findAll()).thenReturn(List.of(
        pipeline("pipeline-1", sink("a?b", "dataset-id")), pipeline("pipeline-2", otherSink)));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("a_b")));

    assertFalse(migration.shouldExecute());
  }

  @Test
  void keepsUnboundSinkThatWasConfiguredAfterSinksCouldBeBound() throws IOException {
    var pipeline = pipeline("pipeline-1", sink("a?b", null));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("a_b")));

    assertFalse(migration.shouldExecute());
    migration.executeMigration();

    assertEquals(Optional.of("a?b"), DatasetSinkBinding.getDatasetName(pipeline.getActions().get(0)));
    verify(pipelineStorage, never()).updateElement(any());
  }

  @Test
  void continuesAfterAFailedPipelineAndReportsTheFailure() {
    var failing = pipeline("pipeline-1", legacySink("a?b"));
    var succeeding = pipeline("pipeline-2", legacySink("c?d"));
    when(pipelineStorage.findAll()).thenReturn(List.of(failing, succeeding));
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("a_b"), dataset("c_d")));
    doThrow(new IllegalStateException("conflict")).when(pipelineStorage).updateElement(failing);

    var exception = assertThrows(IOException.class, migration::executeMigration);

    assertTrue(exception.getMessage().contains("pipeline-1"));
    verify(pipelineStorage).updateElement(succeeding);
  }

  private Pipeline pipeline(String pipelineId, DataSinkInvocation sink) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId(pipelineId);
    pipeline.setName(pipelineId);
    pipeline.setActions(List.of(sink));
    return pipeline;
  }

  private DataSinkInvocation legacySink(String name) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name));
    sink.setStaticProperties(properties);
    return sink;
  }

  private DataSinkInvocation sink(String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name));
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId));
    sink.setStaticProperties(properties);
    return sink;
  }

  private DatasetMetadata dataset(String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId("id-" + name);
    dataset.setMeasureName(name);
    return dataset;
  }
}
