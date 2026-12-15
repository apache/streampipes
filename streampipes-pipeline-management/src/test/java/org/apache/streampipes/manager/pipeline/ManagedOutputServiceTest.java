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

import org.apache.streampipes.manager.storage.PipelineStorageService;
import org.apache.streampipes.manager.util.GroundingUtils;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkDescription;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.OutputProducer;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManagedOutputServiceTest {
  private static final ManagingResource MANAGING_RESOURCE = new ManagingResource("adapter", "adapter-1");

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
    output.setElementId("stream-A");
    output.setEventGrounding(GroundingUtils.createEventGrounding());
    var management = new ManagedOutputService(resources, null);
    var preview = management.prepareSink(output, new DataSinkInvocation(description));
    assertThrows(IllegalArgumentException.class,
        () -> management.configure(MANAGING_RESOURCE, output, List.of(preview), List.of()));
    ((FreeTextStaticProperty) preview.getStaticProperties().getFirst()).setValue("first");
    var children = management.configure(MANAGING_RESOURCE, output, List.of(preview), List.of());
    var child = children.getFirst();
    assertFalse(child.isRunning());
    assertEquals(MANAGING_RESOURCE, child.getManagedBy());
    var storedSink = child.getActions().getFirst();
    ((FreeTextStaticProperty) storedSink.getStaticProperties().getFirst()).setValue("second");
    var edited = management.configure(MANAGING_RESOURCE, output, List.of(storedSink), children).getFirst();
    assertEquals(child.getPipelineId(), edited.getPipelineId());
    assertEquals(MANAGING_RESOURCE, edited.getManagedBy());
    assertEquals(storedSink.getElementId(), edited.getActions().getFirst().getElementId());
    assertEquals(output.getElementId(), edited.getStreams().getFirst().getElementId());

    var duplicate = management.configure(MANAGING_RESOURCE, output, List.of(storedSink, storedSink), children);
    assertEquals(child.getPipelineId(), duplicate.getFirst().getPipelineId());
    assertNotEquals(child.getPipelineId(), duplicate.getLast().getPipelineId());
    output.setElementId("stream-B");
    var moved = management.configure(MANAGING_RESOURCE, output, List.of(storedSink), children).getFirst();
    assertNotEquals(child.getPipelineId(), moved.getPipelineId());
    assertNotEquals(storedSink.getElementId(), moved.getActions().getFirst().getElementId());
  }

  @Test
  void resolvesOnlyMarkedPipelinesOnTheParentOutputStream() {
    var resources = mock(SpResourceManager.class);
    var pipelines = mock(PipelineResourceManager.class);
    var db = mock(IPipelineStorage.class);
    when(resources.managePipelines()).thenReturn(pipelines);
    when(pipelines.getDb()).thenReturn(db);
    var management = new ManagedOutputService(resources, null);
    var output = new Pipeline();
    var stream = new SpDataStream();
    stream.setElementId("stream-A");
    output.setStreams(List.of(stream));
    output.setActions(List.of(new DataSinkInvocation()));
    when(db.getElementById("sink")).thenReturn(output);

    var parent = mock(OutputProducer.class);
    when(parent.managingResource()).thenReturn(MANAGING_RESOURCE);
    when(db.findByManagingResource(MANAGING_RESOURCE)).thenReturn(List.of(output));
    when(parent.outputStreamIds()).thenReturn(List.of("stream-B", "stream-A"));
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    output.setManagedBy(new ManagingResource("ai-pipeline", "adapter-1"));
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    output.setManagedBy(MANAGING_RESOURCE);
    assertEquals(List.of(output), management.resolve(parent));
    assertEquals(PipelineHealthStatus.OK, management.health(parent, false));
    assertEquals(PipelineHealthStatus.OK, management.health(parent, true));
    output.setRunning(true);
    assertEquals(PipelineHealthStatus.OK, management.health(parent, false));
    when(db.findByManagingResource(MANAGING_RESOURCE)).thenReturn(List.of(output, new Pipeline()));
    assertEquals(PipelineHealthStatus.FAILURE, management.health(parent, false));
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    when(db.findByManagingResource(MANAGING_RESOURCE)).thenReturn(List.of(output));
    assertFalse(management.hasOutput(parent, "unrelated"));
    output.setActions(List.of());
    assertFalse(management.hasOutput(parent, "sink"));
    output.setActions(List.of(new DataSinkInvocation()));
    when(parent.outputStreamIds()).thenReturn(List.of("stream-B", "stream-C"));
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    when(parent.outputStreamIds()).thenReturn(List.of());
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    stream.setElementId(null);
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
  }

  @Test
  void adapterWithoutAnOutputStreamResolvesNoChildren() {
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    var management = new ManagedOutputService(mock(SpResourceManager.class, RETURNS_DEEP_STUBS), null);
    assertEquals(List.of(), adapter.outputStreamIds());
    assertEquals(List.of(), management.resolve(adapter));
  }

  @Test
  void editsOnlyOneRunningSinkAndRejectsStaleOutputRevisions() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter");
    adapter.setCorrespondingDataStreamElementId("source");
    adapter.setRunning(true);
    var ids = List.of("first", "second");
    var target = new ManagedOutputs.Target("output", "source", "Source", false, false);
    var producer = new ManagedOutputs.Producer(adapter, "r1", true, "source", List.of(target));
    var stream = new SpDataStream();
    stream.setElementId("source");
    stream.setEventGrounding(GroundingUtils.createEventGrounding());
    when(resources.manageDataStreams().getDb().getElementById("source")).thenReturn(stream);
    var description = new DataSinkDescription();
    description.setName("Archive");
    description.setAppId("sink");
    description.setSpDataStreams(List.of(new SpDataStream()));
    when(resources.getPipelineElementDescriptionStorage().getDataSinkByAppId("sink")).thenReturn(description);
    var original = new DataSinkInvocation(description);
    var db = resources.managePipelines().getDb();
    var children = service.configure(adapter.managingResource(), stream, List.of(original, original), List.of());
    for (int i = 0; i < children.size(); i++) {
      var child = children.get(i);
      child.setPipelineId(ids.get(i));
      child.setRunning(true);
      child.setRev("rev");
      when(db.getElementById(child.getPipelineId())).thenReturn(child);
    }
    when(db.findByManagingResource(adapter.managingResource())).thenReturn(children);
    var view = service.describe(producer, true);
    assertEquals("first", view.outputs().getFirst().sinks().getFirst().id());
    var change = new ManagedOutputs.Change(view.revision(), "output", ManagedOutputs.Operation.EDIT, "first", original);
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.stopPipeline("first", false, null)).thenReturn(success);
      when(manager.startPipeline("first", null)).thenReturn(success);
    }); var storage = mockConstruction(PipelineStorageService.class)) {
      service.change(producer, change);
      assertEquals(2, executions.constructed().size());
      verify(executions.constructed().get(0)).stopPipeline("first", false, null);
      verify(executions.constructed().get(1)).startPipeline("first", null);
      verify(storage.constructed().getFirst()).updatePipeline();
      assertTrue(children.getLast().isRunning());
      children.getFirst().setRunning(true);

      children.getFirst().setRev("changed");
      assertThrows(StorageConflictException.class, () -> service.change(producer, change));
      var remove = new ManagedOutputs.Change(service.describe(producer, true).revision(), "output",
          ManagedOutputs.Operation.REMOVE, "first", null);
      service.change(producer, remove);
      verify(resources.managePipelines()).delete("first");
      assertTrue(children.getLast().isRunning());
      assertTrue(adapter.isRunning());
    }
  }

  @Test
  void validatesDestinationAndRevisionBeforeCreatingAndStartingAnOwnedSink() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter");
    adapter.setCorrespondingDataStreamElementId("source");
    var target = new ManagedOutputs.Target("output", "source", "Source", false, false);
    var producer = new ManagedOutputs.Producer(adapter, "r1", true, "source", List.of(target));
    var description = new DataSinkDescription();
    description.setAppId("sink");
    description.setName("Archive");
    description.setSpDataStreams(List.of(new SpDataStream()));
    var sink = new DataSinkInvocation(description);
    when(resources.managePipelines().getDb().findByManagingResource(adapter.managingResource())).thenReturn(List.of());
    var stale = new ManagedOutputs.Change("old", "output", ManagedOutputs.Operation.ADD, null, sink);
    assertThrows(StorageConflictException.class, () -> service.change(producer, stale));
    var shared = new ManagedOutputs.Target("output", "source", "Source", true, false);
    assertThrows(IllegalArgumentException.class, () -> shared.validate(List.of(sink)));
    var required = new ManagedOutputs.Target("output", "source", "Source", false, true);
    assertThrows(IllegalArgumentException.class, () -> required.validate(List.of(sink)));
    var dataset = new DataSinkInvocation();
    dataset.setAppId(DatasetSinkBinding.APP_ID);
    required.validate(List.of(dataset));

    var permission = new Permission();
    permission.setOwnerSid("owner");
    when(resources.managePermissions().findForObjectId("source")).thenReturn(List.of(permission));
    var stream = new SpDataStream();
    stream.setElementId("source");
    stream.setEventGrounding(GroundingUtils.createEventGrounding());
    when(resources.manageDataStreams().getDb().getElementById("source")).thenReturn(stream);
    when(resources.getPipelineElementDescriptionStorage().getDataSinkByAppId("sink")).thenReturn(description);
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) ->
        when(manager.startPipeline(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.isNull()))
            .thenReturn(success))) {
      var add = new ManagedOutputs.Change(service.describe(producer, true).revision(), "output",
          ManagedOutputs.Operation.ADD, null, sink);
      service.change(producer, add);
      verify(executions.constructed().getLast()).startPipeline(org.mockito.ArgumentMatchers.anyString(),
          org.mockito.ArgumentMatchers.isNull());
    }
  }

  @Test
  void excludesConcurrentChangesThroughoutNestedProducerEdits() {
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    try (var outer = ManagedOutputService.beginEdit(adapter)) {
      try (var nested = ManagedOutputService.beginEdit(adapter)) {
        assertEquals(MANAGING_RESOURCE, adapter.managingResource());
      }
      CompletableFuture.runAsync(() -> assertThrows(StorageConflictException.class,
          () -> ManagedOutputService.beginEdit(adapter))).join();
    }
    try (var next = ManagedOutputService.beginEdit(adapter)) {
      assertEquals(MANAGING_RESOURCE, adapter.managingResource());
    }
  }

  @Test
  void failedProducerWriteRemovesNewChildAndReleasesEditGuard() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    var child = new Pipeline();
    child.setManagedBy(MANAGING_RESOURCE);
    child.setPipelineId("child");
    var db = resources.managePipelines().getDb();
    when(db.findByManagingResource(MANAGING_RESOURCE)).thenReturn(List.of());
    try (var managers = mockConstruction(PipelineManager.class)) {
      assertThrows(StorageConflictException.class,
          () -> service.save(adapter, List.of(), List.of(child), "user", () -> {
            throw new StorageConflictException("parent changed");
          }));
      verify(managers.constructed().getFirst()).addPipeline("user", child);
      verify(resources.managePipelines()).delete("child");
      service.save(adapter, List.of(), List.of(), "user", () -> { });
    }
  }

  private Pipeline output(String id) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId(id);
    pipeline.setName(id);
    pipeline.setManagedBy(MANAGING_RESOURCE);
    var stream = new SpDataStream();
    stream.setElementId("source");
    pipeline.setStreams(List.of(stream));
    pipeline.setActions(List.of(new DataSinkInvocation()));
    return pipeline;
  }

  @Test
  void producerOperationsContinuePastFailedOutputsAndForceStopRunningSiblings() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var outputs = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    adapter.setCorrespondingDataStreamElementId("source");
    var first = output("first");
    var second = output("second");
    var third = output("third");
    when(resources.managePipelines().getDb().findByManagingResource(adapter.managingResource()))
        .thenReturn(List.of(first, second, third));
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    var failure = new PipelineOperationStatus();
    failure.setSuccess(false);
    failure.setTitle("Extension unavailable");
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.startPipeline("first", null)).thenReturn(success);
      when(manager.startPipeline("second", null)).thenReturn(failure);
      when(manager.getPipeline("second")).thenReturn(second);
      when(manager.startPipeline("third", null)).thenReturn(success);
      when(manager.stopPipeline("first", false, null)).thenReturn(failure);
      when(manager.stopPipeline("third", false, null)).thenReturn(success);
      when(manager.stopPipeline("first", true, null)).thenAnswer(call -> {
        first.setRunning(false);
        return failure;
      });
      when(manager.getPipeline("first")).thenReturn(first);
      when(manager.stopPipeline("third", true, null)).thenReturn(success);
    })) {
      var result = outputs.startProducer(adapter, () -> first.isRunning() && third.isRunning());
      assertTrue(result.result());
      assertEquals(1, result.warnings().size());
      assertTrue(result.warnings().getFirst().contains("second"));
      assertFalse(second.isRunning());
      assertEquals(1, outputs.stopOutputs(adapter, false).size());
      assertTrue(first.isRunning());
      assertFalse(third.isRunning());
      third.setRunning(true);
      var warnings = outputs.stopOutputs(adapter, true);
      assertEquals(1, warnings.size());
      assertTrue(warnings.getFirst().contains("unconfirmed"));
      assertFalse(first.isRunning());
      assertFalse(third.isRunning());
      verify(executions.constructed().getLast()).stopPipeline("third", true, null);
    }
  }

  @Test
  void failedProducerOnlyRollsBackOutputsStartedByThisRequest() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var outputs = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    adapter.setCorrespondingDataStreamElementId("source");
    var running = output("running");
    running.setRunning(true);
    var idle = output("idle");
    when(resources.managePipelines().getDb().findByManagingResource(adapter.managingResource()))
        .thenReturn(List.of(running, idle));
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.startPipeline("idle", null)).thenReturn(success);
      when(manager.stopPipeline("idle", false, null)).thenReturn(success);
    })) {
      assertThrows(IllegalStateException.class, () -> outputs.startProducer(adapter, () -> {
        throw new IllegalStateException("Producer failed");
      }));
      assertEquals(2, executions.constructed().size());
      verify(executions.constructed().getLast()).stopPipeline("idle", false, null);
      assertTrue(running.isRunning());
      assertFalse(idle.isRunning());
    }
  }

  @Test
  void failedSecondSinkRollsBackFirstUsingPipelineManager() {
    var first = new Pipeline();
    var second = new Pipeline();
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    var failure = new PipelineOperationStatus();
    failure.setTitle("Extension unavailable");
    first.setPipelineId("first");
    second.setPipelineId("second");
    var resources = mock(SpResourceManager.class);
    var pipelines = mock(PipelineResourceManager.class);
    when(resources.managePipelines()).thenReturn(pipelines);
    when(pipelines.getDb()).thenReturn(mock(IPipelineStorage.class));
    var outputs = new ManagedOutputService(resources, null);
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.startPipeline("first", null)).thenReturn(success);
      when(manager.startPipeline("second", null)).thenReturn(failure);
      when(manager.getPipeline("second")).thenReturn(second);
      when(manager.stopPipeline("first", false, null)).thenReturn(success);
    })) {
      assertThrows(IllegalStateException.class, () -> outputs.transition(List.of(first, second), true));
      verify(executions.constructed().getLast()).stopPipeline("first", false, null);
      assertFalse(first.isRunning());
      assertFalse(second.isRunning());
      assertEquals(PipelineHealthStatus.FAILURE, second.getHealthStatus());
    }
  }
}
