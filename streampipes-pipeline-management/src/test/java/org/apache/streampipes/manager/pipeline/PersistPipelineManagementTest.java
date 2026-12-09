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

package org.apache.streampipes.manager.pipeline;

import org.apache.streampipes.manager.execution.PipelineExecutor;
import org.apache.streampipes.manager.util.GroundingUtils;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkDescription;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.PersistPipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PersistPipelineManagementTest {
  @Test
  void previewAllowsIncompleteSettingsAndEditsRetainTheOwnedIds() {
    var resources = mock(SpResourceManager.class);
    var catalog = mock(IPipelineElementDescriptionStorage.class);
    when(resources.getPipelineElementDescriptionStorage()).thenReturn(catalog);
    var description = new DataSinkDescription();
    description.setAppId("sink");
    description.setName("Archive");
    description.setSpDataStreams(List.of(new SpDataStream()));
    var setting = new FreeTextStaticProperty("destination", "Destination", "");
    setting.setOptional(false);
    description.setStaticProperties(List.of(setting));
    when(catalog.getDataSinkByAppId("sink")).thenReturn(description);

    var output = new SpDataStream();
    output.setEventGrounding(GroundingUtils.createEventGrounding());
    var management = new PersistPipelineManagement(resources, null);
    var preview = management.prepareSink(output, new DataSinkInvocation(description));
    assertThrows(IllegalArgumentException.class, () -> management.configure(output, List.of(preview), List.of()));
    ((FreeTextStaticProperty) preview.getStaticProperties().getFirst()).setValue("first");
    var children = management.configure(output, List.of(preview), List.of());
    var child = children.getFirst();
    assertFalse(child.isRunning());
    var storedSink = child.getActions().getFirst();
    ((FreeTextStaticProperty) storedSink.getStaticProperties().getFirst()).setValue("second");
    var edited = management.configure(output, List.of(storedSink), children).getFirst();
    assertEquals(child.getPipelineId(), edited.getPipelineId());
    assertEquals(storedSink.getElementId(), edited.getActions().getFirst().getElementId());
    assertEquals(output.getElementId(), edited.getStreams().getFirst().getElementId());
  }

  @Test
  void failedSecondSinkRollsBackFirstUsingParentPermission() {
    var first = new PersistPipeline();
    var second = new PersistPipeline();
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    var failure = new PipelineOperationStatus();
    failure.setTitle("Extension unavailable");
    var outputs = new PersistPipelineManagement(null, null);
    try (var executions = mockConstruction(PipelineExecutor.class, (executor, context) -> {
      var child = (PersistPipeline) context.arguments().getFirst();
      when(executor.startPipeline("parent")).thenAnswer(invocation -> {
        child.setRunning(child == first);
        return child == first ? success : failure;
      });
      when(executor.stopPipeline(false, "parent")).thenAnswer(invocation -> {
        child.setRunning(false);
        return success;
      });
    })) {
      assertThrows(IllegalStateException.class, () -> outputs.transition(List.of(first, second), "parent", true));
      verify(executions.constructed().getLast()).stopPipeline(false, "parent");
      assertFalse(first.isRunning());
      assertFalse(second.isRunning());
      assertEquals(PipelineHealthStatus.FAILURE, second.getHealthStatus());
    }
  }
}
