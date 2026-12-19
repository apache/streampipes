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
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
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
import org.apache.streampipes.storage.api.exceptions.StorageException;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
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
    assertNull(child.getPipelineId());
    child.setPipelineId("stored-id");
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

    var parent = mock(OutputProducer.class);
    when(parent.managingResource()).thenReturn(MANAGING_RESOURCE);
    when(parent.getManagedPipelineIds()).thenReturn(List.of("sink"));
    output.setPipelineId("sink");
    when(db.getElementById("sink")).thenReturn(output);
    when(parent.outputStreamIds()).thenReturn(List.of("stream-B", "stream-A"));
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    output.setManagedBy(new ManagingResource("ai-pipeline", "adapter-1"));
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    output.setManagedBy(MANAGING_RESOURCE);
    assertEquals(List.of(output), management.resolve(parent));
    when(parent.getManagedPipelineIds()).thenReturn(List.of("sink", "invalid"));
    when(db.getElementById("invalid")).thenReturn(new Pipeline());
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
    when(parent.getManagedPipelineIds()).thenReturn(List.of("sink"));
    output.setActions(List.of());
    assertThrows(IllegalStateException.class, () -> management.resolve(parent));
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
  void rejectsStaleChildRevisionsBeforeSavingTheProducer() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var parent = new AdapterDescription();
    parent.setElementId("adapter-1");
    var previous = output("sink");
    var current = output("sink");
    current.setRev("updated");
    when(resources.managePipelines().getDb().getElementById("sink")).thenReturn(current);
    assertNotEquals(service.revision(parent, List.of(previous)), service.revision(parent, List.of(current)));
    assertThrows(StorageConflictException.class,
        () -> service.prepareUpdate(parent, List.of(previous)));
  }

  @Test
  void failedProducerWriteRemovesNewChild() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    var child = new Pipeline();
    child.setManagedBy(MANAGING_RESOURCE);
    try (var managers = mockConstruction(PipelineManager.class, (manager, context) ->
        when(manager.addPipeline("user", child)).thenReturn("child"))) {
      assertThrows(StorageConflictException.class,
          () -> service.save(adapter, List.of(), List.of(child), "user", () -> {
            throw new StorageConflictException("parent changed");
          }));
      verify(managers.constructed().getFirst()).addPipeline("user", child);
      verify(resources.managePipelines()).delete("child");
      assertTrue(adapter.getManagedPipelineIds().isEmpty());
    }
  }

  @Test
  void failedAdditionPreservesPreviousSinksAndSkipsParentWrite() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var parent = new AdapterDescription();
    parent.setElementId("adapter-1");
    var previous = List.of(output("old"));
    when(resources.managePipelines().getDb().getElementById("old")).thenReturn(previous.getFirst());
    var first = output("first");
    var second = output("second");
    try (var managers = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.addPipeline("user", first)).thenReturn("first");
      when(manager.addPipeline("user", second)).thenThrow(new StorageException("failed"));
    })) {
      assertThrows(StorageException.class, () -> service.save(parent, previous, List.of(first, second),
          "user", () -> fail("Parent must remain unchanged")));
      verify(resources.managePipelines()).delete("first");
      verify(resources.managePipelines(), never()).delete("old");
    }
  }

  @Test
  void cleanupFailureAfterCommitStillAttemptsEveryRemoval() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var previous = List.of(output("first"), output("second"));
    var pipelines = resources.managePipelines();
    doThrow(new StorageConflictException("changed")).when(pipelines).delete("first");
    assertThrows(StorageException.class, () -> service.migrate(previous, List.of()));
    verify(resources.managePipelines()).delete("second");
  }

  private void bind(AdapterDescription adapter, IPipelineStorage db, List<Pipeline> children) {
    adapter.setManagedPipelineIds(children.stream().map(Pipeline::getPipelineId).toList());
    children.forEach(child -> when(db.getElementById(child.getPipelineId())).thenReturn(child));
  }

  @Test
  void saveReplacesSubmittedIdsWithRetainedAndCreatedPipelines() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var parent = new AdapterDescription();
    parent.setElementId("adapter-1");
    parent.setManagedPipelineIds(List.of("injected"));
    var retained = output("retained");
    retained.setRev("r1");
    var removed = output("removed");
    var added = output(null);
    var db = resources.managePipelines().getDb();
    when(db.getElementById("retained")).thenReturn(retained);
    when(db.getElementById("removed")).thenReturn(removed);
    try (var managers = mockConstruction(PipelineManager.class, (manager, context) ->
        when(manager.addPipeline("user", added)).thenReturn("added"))) {
      service.save(parent, List.of(removed, retained), List.of(added, retained), "user",
          () -> assertEquals(List.of("added", "retained"), parent.getManagedPipelineIds()));
      verify(db, never()).getElementById("injected");
    }
  }

  @Test
  void missingReferencesDoNotBlockValidSiblings() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    adapter.setCorrespondingDataStreamElementId("source");
    adapter.setManagedPipelineIds(List.of("missing", "valid"));
    var db = resources.managePipelines().getDb();
    var valid = output("valid");
    when(db.getElementById("missing")).thenReturn(null);
    when(db.getElementById("valid")).thenReturn(valid);
    assertEquals(List.of(valid), service.resolve(adapter));
    assertEquals(List.of("Invalid output pipeline missing"), service.stopOutputs(adapter, false));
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
    bind(adapter, resources.managePipelines().getDb(), List.of(first, second, third));
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    var failure = new PipelineOperationStatus();
    failure.setSuccess(false);
    failure.setTitle("Extension unavailable");
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.startPipeline("first", null)).thenReturn(success);
      when(manager.stopPipeline("second", false, null)).thenReturn(failure);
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
    bind(adapter, resources.managePipelines().getDb(), List.of(running, idle));
    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    try (var executions = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.startPipeline("idle", null)).thenReturn(success);
      when(manager.stopPipeline("idle", false, null)).thenReturn(success);
    })) {
      assertThrows(IllegalStateException.class, () -> outputs.startProducer(adapter, () -> {
        throw new IllegalStateException("Producer failed");
      }));
      assertEquals(1, executions.constructed().size());
      verify(executions.constructed().getLast()).stopPipeline("idle", false, null);
      assertTrue(running.isRunning());
      assertFalse(idle.isRunning());
    }
  }

  @Test
  void failedMigrationMarksOnlyTheAffectedSinkAndContinuesWithSiblings() throws Exception {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var service = new ManagedOutputService(resources, null);
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    adapter.setCorrespondingDataStreamElementId("source");
    var previous = List.of(output("first"), output("second"), output("third"));
    var configured = List.of(output("first"), output("second"), output("third"));
    var db = resources.managePipelines().getDb();
    bind(adapter, db, previous);
    try (var writes = mockConstruction(PipelineStorageService.class, (storage, context) -> {
      if (context.arguments().get(1) == configured.get(1)) {
        doThrow(new StorageException("migration failed")).when(storage).updatePipeline();
      }
    })) {
      var warnings = service.migrate(previous, configured);
      assertEquals(1, warnings.size());
      var failed = previous.get(1);
      assertEquals(warnings, failed.getPipelineNotifications());
      assertFalse(failed.isValid());
      assertEquals(PipelineHealthStatus.REQUIRES_ATTENTION, failed.getHealthStatus());
      verify(db).updateElement(failed);
      assertEquals(3, writes.constructed().size());
      writes.constructed().forEach(storage -> verify(storage).updatePipeline());
    }

    var success = new PipelineOperationStatus();
    success.setSuccess(true);
    try (var starts = mockConstruction(PipelineManager.class, (manager, context) -> {
      when(manager.startPipeline("first", null)).thenReturn(success);
      when(manager.startPipeline("third", null)).thenReturn(success);
    })) {
      var result = service.startProducer(adapter, () -> true);
      assertTrue(result.result());
      assertEquals(1, starts.constructed().size());
      assertTrue(previous.getFirst().isRunning());
      assertFalse(previous.get(1).isRunning());
      assertTrue(previous.getLast().isRunning());
    }
  }
}
