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

package org.apache.streampipes.manager.execution.task;

import org.apache.streampipes.manager.execution.PipelineExecutionInfo;
import org.apache.streampipes.manager.execution.PipelineExecutionTaskFactory;
import org.apache.streampipes.manager.execution.PipelineExecutor;
import org.apache.streampipes.manager.execution.http.BasePipelineElementSubmitter;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.message.PipelineStatusMessageType;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.resource.management.DatasetMetadataResourceManager;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BindDatasetSinksTaskTest {

  private static final String DATASET_ID = "dataset-id";

  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final IPipelineStorage pipelineStorage = mock(IPipelineStorage.class);
  private final BindDatasetSinksTask task = new BindDatasetSinksTask(datasetStorage);

  @Test
  void boundSinkKeepsItsBindingAndGetsTheCurrentDatasetName() {
    when(datasetStorage.getElementById(DATASET_ID)).thenReturn(dataset(DATASET_ID, "renamed"));
    var sink = datasetSink("old name", DATASET_ID);

    execute(sink);

    assertBinding(sink, "renamed", DATASET_ID);
    verify(datasetStorage, never()).getByMeasureName(any());
  }

  @Test
  void boundSinkWhoseDatasetWasDeletedIsUnbound() {
    var sink = datasetSink("machine", DATASET_ID);

    execute(sink);

    assertBinding(sink, "machine", null);
  }

  @Test
  void boundSinkWhoseDatasetWasDeletedIsBoundToTheDatasetThatNowHasItsName() {
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset("new-id", "machine"));
    var sink = datasetSink("machine", DATASET_ID);

    execute(sink);

    assertBinding(sink, "machine", "new-id");
  }

  @Test
  void unboundSinkIsBoundToTheDatasetWithExactlyItsName() {
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset(DATASET_ID, "machine"));
    var sink = datasetSink("machine", null);

    execute(sink);

    assertBinding(sink, "machine", DATASET_ID);
  }

  @Test
  void unboundSinkWithSurroundingWhitespaceIsBoundToTheDatasetWithTheTrimmedName() {
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset(DATASET_ID, "machine"));
    var sink = datasetSink(" machine ", null);

    execute(sink);

    assertBinding(sink, "machine", DATASET_ID);
  }

  @Test
  void unboundSinkWithoutMatchingDatasetIsLeftAsItIs() {
    var sink = datasetSink("machine", null);

    execute(sink);

    assertBinding(sink, "machine", null);
  }

  @Test
  void sinkConfiguredBeforeTheBindingExistedIsBound() {
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset(DATASET_ID, "machine"));
    var sink = datasetSink("machine", null);
    sink.getStaticProperties().remove(1);

    execute(sink);

    assertBinding(sink, "machine", DATASET_ID);
  }

  @Test
  void otherSinksAreIgnored() {
    var sink = datasetSink("machine", null);
    sink.setAppId("org.apache.streampipes.sinks.other");

    execute(sink);

    verify(datasetStorage, never()).getByMeasureName(any());
    assertEquals(2, sink.getStaticProperties().size());
  }

  @Test
  void bindingIsPersistedWhenThePipelineStarts() {
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset(DATASET_ID, "machine"));
    var pipeline = pipeline(datasetSink("machine", null));

    var status = start(pipeline, true);

    assertTrue(status.isSuccess());
    verify(pipelineStorage).updateElement(pipeline);
    assertBinding(pipeline.getActions().get(0), "machine", DATASET_ID);
  }

  @Test
  void nothingIsPersistedWhenTheSinkCannotBeStarted() {
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset(DATASET_ID, "machine"));
    var pipeline = pipeline(datasetSink("machine", null));

    var status = start(pipeline, false);

    assertFalse(status.isSuccess());
    verify(pipelineStorage, never()).updateElement(any());
  }

  @Test
  void startTasksBindDatasetSinksBeforeTheInvocationIsSubmitted() {
    var tasks = PipelineExecutionTaskFactory.makeStartPipelineTasks(new Pipeline(), null, resourceManager());

    var taskTypes = tasks.stream().map(Object::getClass).toList();
    assertTrue(taskTypes.contains(BindDatasetSinksTask.class));
    assertTrue(taskTypes.indexOf(BindDatasetSinksTask.class) < taskTypes.indexOf(SubmitRequestTask.class));
    assertEquals(StorePipelineStatusTask.class, taskTypes.get(taskTypes.size() - 1));
  }

  private PipelineOperationStatus start(Pipeline pipeline, boolean invocationSucceeds) {
    var resourceManager = resourceManager();
    var invocationStatus = new PipelineOperationStatus();
    invocationStatus.setSuccess(invocationSucceeds);
    var submitter = mock(BasePipelineElementSubmitter.class);
    when(submitter.submit(any())).thenReturn(invocationStatus);
    List<PipelineExecutionTask> tasks = List.of(
        task,
        new SubmitRequestTask(submitter),
        new AfterInvocationTask(PipelineStatusMessageType.PIPELINE_STARTED),
        new StorePipelineStatusTask(resourceManager, true, false));

    try (var factory = mockStatic(PipelineExecutionTaskFactory.class, CALLS_REAL_METHODS)) {
      factory.when(() -> PipelineExecutionTaskFactory.makeStartPipelineTasks(pipeline, null, resourceManager))
          .thenReturn(tasks);
      return new PipelineExecutor(pipeline, null, resourceManager).startPipeline();
    }
  }

  private SpResourceManager resourceManager() {
    var resourceManager = mock(SpResourceManager.class);
    var pipelines = mock(PipelineResourceManager.class);
    var datasets = mock(DatasetMetadataResourceManager.class);
    when(resourceManager.managePipelines()).thenReturn(pipelines);
    when(pipelines.getDb()).thenReturn(pipelineStorage);
    when(resourceManager.manageDataLakeMeasures()).thenReturn(datasets);
    when(datasets.getDb()).thenReturn(datasetStorage);
    return resourceManager;
  }

  private void execute(DataSinkInvocation sink) {
    var pipeline = pipeline(sink);
    task.executeTask(pipeline, PipelineExecutionInfo.create(pipeline));
  }

  private void assertBinding(DataSinkInvocation sink, String expectedName, String expectedDatasetId) {
    assertEquals(Optional.of(expectedName), DatasetSinkBinding.getDatasetName(sink));
    assertEquals(Optional.ofNullable(expectedDatasetId), DatasetSinkBinding.getDatasetId(sink));
  }

  private Pipeline pipeline(DataSinkInvocation sink) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId("pipeline-1");
    pipeline.setName("Pipeline");
    pipeline.setSepas(new ArrayList<>());
    pipeline.setActions(new ArrayList<>(List.of(sink)));
    return pipeline;
  }

  private DataSinkInvocation datasetSink(String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setElementId("sink-1");
    sink.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name));
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId));
    sink.setStaticProperties(properties);
    return sink;
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
