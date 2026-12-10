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

import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StorePipelineStatusTaskTest {

  private final IPipelineStorage pipelineStorage = mock(IPipelineStorage.class);
  private StorePipelineStatusTask startTask;

  @BeforeEach
  void setUp() {
    var resourceManager = mock(SpResourceManager.class);
    var pipelineManager = mock(PipelineResourceManager.class);
    when(resourceManager.managePipelines()).thenReturn(pipelineManager);
    when(pipelineManager.getDb()).thenReturn(pipelineStorage);
    startTask = new StorePipelineStatusTask(resourceManager, true, false);
  }

  @Test
  void storesTheStartedPipeline() {
    var pipeline = pipeline("1-a");

    startTask.executeTask(pipeline, null);

    assertTrue(pipeline.isRunning());
    verify(pipelineStorage).updateElement(pipeline);
  }

  @Test
  void storesTheRunningStateOnTheLatestRevisionIfThePipelineChangedWhileStarting() {
    var pipeline = pipeline("1-a");
    var storedRevisions = new ArrayList<String>();
    doAnswer(invocation -> {
      var rev = invocation.<Pipeline>getArgument(0).getRev();
      storedRevisions.add(rev);
      if ("1-a".equals(rev)) {
        throw new StorageConflictException("conflict");
      }
      return null;
    }).when(pipelineStorage).updateElement(any());
    when(pipelineStorage.getElementById("pipeline-id")).thenReturn(pipeline("2-b"));

    startTask.executeTask(pipeline, null);

    assertEquals(List.of("1-a", "2-b"), storedRevisions);
    assertTrue(pipeline.isRunning());
  }

  @Test
  void keepsTheNameOfADatasetThatWasRenamedWhileThePipelineWasStarting() {
    var pipeline = pipeline("1-a");
    pipeline.setActions(List.of(datasetSink("sink-1", "old", "dataset-id"), datasetSink("sink-2", "robot", "other")));
    var latest = pipeline("2-b");
    latest.setActions(List.of(datasetSink("sink-1", "new", "dataset-id"), datasetSink("sink-2", "x", "unrelated")));
    doThrow(new StorageConflictException("conflict")).doReturn(pipeline)
        .when(pipelineStorage).updateElement(pipeline);
    when(pipelineStorage.getElementById("pipeline-id")).thenReturn(latest);

    startTask.executeTask(pipeline, null);

    assertEquals("2-b", pipeline.getRev());
    assertEquals(Optional.of("new"), DatasetSinkBinding.getDatasetName(pipeline.getActions().get(0)));
    assertEquals(Optional.of("robot"), DatasetSinkBinding.getDatasetName(pipeline.getActions().get(1)));
    assertTrue(pipeline.isRunning());
  }

  @Test
  void givesUpAfterASecondConflict() {
    var pipeline = pipeline("1-a");
    doThrow(new StorageConflictException("conflict")).when(pipelineStorage).updateElement(any());
    when(pipelineStorage.getElementById("pipeline-id")).thenReturn(pipeline("2-b"));

    assertDoesNotThrow(() -> startTask.executeTask(pipeline, null));

    verify(pipelineStorage, times(2)).updateElement(pipeline);
  }

  private DataSinkInvocation datasetSink(String elementId, String datasetName, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setElementId(elementId);
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStaticProperties(new ArrayList<>(List.of(
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, datasetName),
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId))));
    return sink;
  }

  private Pipeline pipeline(String rev) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId("pipeline-id");
    pipeline.setName("pipeline");
    pipeline.setRev(rev);
    pipeline.setSepas(new ArrayList<>());
    pipeline.setActions(new ArrayList<>());
    return pipeline;
  }
}
