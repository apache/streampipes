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

import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.matching.PipelineVerificationHandlerV2;
import org.apache.streampipes.manager.pipeline.update.DatasetSinkRetargeting;
import org.apache.streampipes.manager.storage.PipelineStorageService;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.OutputProducer;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementStatus;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.util.Cloner;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.exceptions.StorageException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class ManagedOutputService {

  private static final Map<ManagingResource, Thread> EDITING = new ConcurrentHashMap<>();

  /** Keep concurrent edits out while a producer stops, rebuilds its outputs and restarts. */
  public static Edit beginEdit(OutputProducer producer) {
    var managingResource = producer.managingResource();
    var thread = Thread.currentThread();
    var current = EDITING.putIfAbsent(managingResource, thread);
    if (current != null && current != thread) {
      throw new StorageConflictException("Outputs are being edited");
    }
    // A producer operation can call save within its existing edit.
    return current == null ? () -> EDITING.remove(managingResource, thread) : () -> { };
  }

  public interface Edit extends AutoCloseable {
    @Override
    void close();
  }

  private final SpResourceManager resources;
  private final ExtensionServiceRequestManager requests;

  public ManagedOutputService(SpResourceManager resources, ExtensionServiceRequestManager requests) {
    this.resources = resources;
    this.requests = requests;
  }

  public ManagedOutputs describe(ManagedOutputs.Producer producer, boolean editable) {
    var pipelines = resolve(producer.parent());
    return describe(producer, editable, pipelines);
  }

  public ManagedOutputs describe(ManagedOutputs.Producer producer, boolean editable, List<Pipeline> pipelines) {
    var valid = pipelines.stream().filter(p -> PipelineResourceManager.managedOutput(producer.parent(), p).isPresent())
        .toList();
    var outputs = producer.targets().stream().map(target -> new ManagedOutputs.Output(target, valid.stream()
        .filter(p -> target.streamId().equals(p.getStreams().getFirst().getElementId()))
        .map(ManagedOutputs.Sink::from).toList())).toList();
    return new ManagedOutputs(revision(producer, pipelines), producer.running(),
        editable && valid.size() == pipelines.size(), outputs);
  }

  /** Change a single sink, leaving the producer and every sibling running. */
  public void change(ManagedOutputs.Producer producer, ManagedOutputs.Change change) {
    var parent = producer.parent();
    try (var edit = beginEdit(parent)) {
      var children = resolve(parent);
      if (!revision(producer, children).equals(change.revision())) {
        throw new StorageConflictException("Outputs changed. Refresh before editing.");
      }
      var target = producer.targets().stream().filter(t -> t.key().equals(change.key())).findFirst()
          .orElseThrow(() -> new IllegalArgumentException("Unknown output stream"));
      var current = children.stream()
          .filter(p -> target.streamId().equals(p.getStreams().getFirst().getElementId())).toList();
      var previous = current.stream().filter(p -> p.getPipelineId().equals(change.id())).toList();
      var add = change.operation() == ManagedOutputs.Operation.ADD;
      var remove = change.operation() == ManagedOutputs.Operation.REMOVE;
      if (change.operation() == null || (add ? change.id() != null : previous.size() != 1)
          || remove != (change.configuration() == null)) {
        throw new IllegalArgumentException("Invalid output sink change");
      }
      target.validateChange(current, change);
      var configured = remove ? List.<Pipeline>of()
          : configureChange(parent, target, change.configuration(), previous);
      var owner = add ? resources.managePermissions().findForObjectId(producer.permissionId()).stream()
          .findFirst().orElseThrow().getOwnerSid() : null;
      boolean start = add ? producer.running() : previous.getFirst().isRunning();
      replace(previous, configured, owner, start, () -> { });
    }
  }

  private List<Pipeline> configureChange(OutputProducer parent, ManagedOutputs.Target target,
                                         DataSinkInvocation sink, List<Pipeline> previous) {
    var source = resources.manageDataStreams().getDb().getElementById(target.streamId());
    if (source == null || !target.streamId().equals(source.getElementId())) {
      throw new IllegalArgumentException("Output stream no longer exists");
    }
    if (!previous.isEmpty()) {
      var original = previous.getFirst().getActions().getFirst();
      if (!original.getAppId().equals(sink.getAppId())) {
        throw new IllegalArgumentException("Cannot change sink type");
      }
      sink.setElementId(original.getElementId());
    }
    return configure(parent.managingResource(), source, List.of(sink), previous);
  }

  /** Accept only sink configuration. Runtime identities and stream connections belong to the server. */
  public List<Pipeline> configure(ManagingResource managingResource, SpDataStream output, List<DataSinkInvocation> sinks,
                                  List<Pipeline> previous) {
    if (managingResource == null) {
      throw new IllegalArgumentException("A managed pipeline requires a parent resource ID");
    }
    var result = new ArrayList<Pipeline>();
    // A sink identity belongs to one producer and one output, even when several outputs use the same sink type.
    var existing = new HashMap<String, Pipeline>();
    for (var child : previous) {
      if (managingResource.equals(child.getManagedBy())
          && Objects.equals(output.getElementId(), child.getStreams().getFirst().getElementId())) {
        existing.put(child.getActions().getFirst().getElementId(), child);
      }
    }
    for (var requested : sinks) {
      var pipeline = build(output, requested, true);
      var original = existing.get(requested.getElementId());
      if (original != null && original.getActions().getFirst().getAppId().equals(requested.getAppId())) {
        existing.remove(requested.getElementId());
        pipeline.setPipelineId(original.getPipelineId());
        pipeline.setRev(original.getRev());
        pipeline.setCreatedAt(original.getCreatedAt());
        pipeline.setCreatedByUser(original.getCreatedByUser());
        pipeline.getActions().getFirst().setElementId(requested.getElementId());
        DatasetSinkRetargeting.unbindRetargetedSinks(original, pipeline);
      } else {
        pipeline.setPipelineId(UUID.randomUUID().toString());
      }
      pipeline.setManagedBy(managingResource);
      result.add(pipeline);
    }
    return result;
  }

  public DataSinkInvocation prepareSink(SpDataStream output, DataSinkInvocation requested) {
    return build(output, requested, false).getActions().getFirst();
  }

  private Pipeline build(SpDataStream output, DataSinkInvocation requested, boolean requireComplete) {
    var description = resources.getPipelineElementDescriptionStorage().getDataSinkByAppId(requested.getAppId());
    if (description == null) {
      throw new IllegalArgumentException("Unknown output sink: " + requested.getAppId());
    }
    var sink = new DataSinkInvocation(description);
    if (sink.getStreamRequirements().size() != 1) {
      throw new IllegalArgumentException("An output sink must accept one input stream: " + sink.getName());
    }
    sink.setStreamRequirements(new Cloner().streams(sink.getStreamRequirements()));
    sink.setInputStreams(List.of(new SpDataStream(output)));
    var stream = new SpDataStream(output);
    stream.setDom("jsplumb_stream");
    sink.setDom("jsplumb_sink");
    sink.setConnectedTo(List.of(stream.getDom()));
    sink.setStaticProperties(new Cloner().staticProperties(requested.getStaticProperties()));
    sink.setConfigured(true);
    var pipeline = new Pipeline();
    pipeline.setName(output.getName() + " - " + sink.getName());
    pipeline.setStreams(List.of(stream));
    pipeline.setActions(List.of(sink));
    pipeline.setHealthStatus(PipelineHealthStatus.OK);
    var verifier = new PipelineVerificationHandlerV2(resources.getServiceDiscovery(), pipeline, requests);
    var validation = verifier.verifyPipeline();
    var modified = verifier.makeModifiedPipeline(validation);
    if (!validation.isPipelineValid() || (requireComplete && !modified.allPipelineElementsValid())) {
      throw new IllegalArgumentException("Invalid output configuration for " + sink.getName());
    }
    return pipeline;
  }

  /** A producer revision alone does not change when a sink is edited independently. */
  public String revision(ManagedOutputs.Producer producer, List<Pipeline> pipelines) {
    var versions = pipelines.stream().map(p -> p.getPipelineId() + ":" + p.getRev()).sorted().toList();
    var snapshot = producer.revision() + ":" + versions;
    return UUID.nameUUIDFromBytes(snapshot.getBytes(StandardCharsets.UTF_8)).toString();
  }

  public List<Pipeline> resolve(OutputProducer parent) {
    var children = resources.managePipelines().getDb().findByManagingResource(parent.managingResource());
    for (var child : children) {
      if (PipelineResourceManager.managedOutput(parent, child).isEmpty()) {
        throw new IllegalStateException("Invalid output pipeline " + child.getPipelineId());
      }
    }
    return children;
  }

  public Map<ManagingResource, List<Pipeline>> groupedOutputs(List<? extends OutputProducer> parents) {
    var managingResources = parents.stream().map(OutputProducer::managingResource).toList();
    return resources.managePipelines().getDb().findByManagingResources(managingResources).stream()
        .collect(Collectors.groupingBy(Pipeline::getManagedBy));
  }

  public PipelineHealthStatus health(OutputProducer parent, boolean running) {
    return PipelineResourceManager.outputHealth(parent, running,
        resources.managePipelines().getDb().findByManagingResource(parent.managingResource()));
  }

  public boolean hasOutput(OutputProducer parent, String id) {
    return PipelineResourceManager.managedOutput(parent, resources.managePipelines().getDb().getElementById(id))
        .isPresent();
  }

  @FunctionalInterface
  public interface ParentWrite<T extends Exception> {
    void save() throws T;
  }

  /** Roll back child changes if the associated producer operation fails. */
  public <T extends Exception> void save(OutputProducer producer, List<Pipeline> previous, List<Pipeline> configured,
                                         String actor, ParentWrite<T> parent) throws T {
    var managingResource = producer.managingResource();
    try (var edit = beginEdit(producer)) {
      var current = resources.managePipelines().getDb().findByManagingResource(managingResource);
      if (!versions(current).equals(versions(previous))) {
        throw new StorageConflictException("Outputs changed. Refresh before editing.");
      }
      replace(previous, configured, actor, false, parent);
    }
  }

  private Map<String, String> versions(List<Pipeline> pipelines) {
    return pipelines.stream().collect(Collectors.toMap(Pipeline::getPipelineId, p -> Objects.toString(p.getRev())));
  }

  private <T extends Exception> void replace(List<Pipeline> previous, List<Pipeline> configured, String actor,
                                             boolean activate, ParentWrite<T> parent) throws T {
    var ids = configured.stream().map(Pipeline::getPipelineId).toList();
    var undo = new ArrayList<Runnable>();
    try {
      var stopped = transition(previous, false);
      if (!stopped.isEmpty()) {
        undo.add(() -> transition(stopped, true));
      }
      for (var pipeline : configured) {
        var db = resources.managePipelines().getDb();
        if (pipeline.getRev() == null) {
          new PipelineManager(resources).addPipeline(actor, pipeline);
          undo.add(() -> resources.managePipelines().delete(pipeline.getPipelineId()));
        } else {
          var original = previous.stream().filter(p -> p.getPipelineId().equals(pipeline.getPipelineId()))
              .findFirst().orElseThrow();
          // A parent stop can advance the pipeline revision after configuration was validated.
          pipeline.setRev(stopped.contains(original) ? db.getElementById(original.getPipelineId()).getRev()
              : original.getRev());
          new PipelineStorageService(db, pipeline).updatePipeline();
          var revision = db.getElementById(pipeline.getPipelineId()).getRev();
          undo.add(() -> {
            // Starting or stopping the replacement also writes runtime state.
            original.setRev(activate ? db.getElementById(original.getPipelineId()).getRev() : revision);
            db.updateElement(original);
          });
        }
      }
      if (activate) {
        var started = transition(configured, true);
        undo.add(() -> transition(started, false));
      }
      parent.save();
    } catch (Exception failure) {
      rollback(undo, Runnable::run, failure);
      throw failure;
    }
    previous.stream().map(Pipeline::getPipelineId).filter(id -> !ids.contains(id))
        .forEach(id -> resources.managePipelines().delete(id));
  }

  @FunctionalInterface
  public interface ProducerStart<T, X extends Exception> {
    T start() throws X;
  }

  /** Start consumers before the first event. A producer failure only rolls back newly started sinks. */
  public <T, X extends Exception> ProducerResult<T> startProducer(OutputProducer parent, ProducerStart<T, X> producer)
      throws X {
    var started = new ArrayList<Pipeline>();
    var warnings = new ArrayList<String>();
    for (var pipeline : lifecycleOutputs(parent, warnings)) {
      if (!pipeline.isRunning()) {
        try {
          execute(pipeline, true, false);
          started.add(pipeline);
        } catch (IllegalStateException failure) {
          warnings.add(failure.getMessage());
        }
      }
    }
    try {
      return new ProducerResult<>(producer.start(), warnings);
    } catch (Exception failure) {
      rollback(started, pipeline -> execute(pipeline, false, false), failure);
      throw failure;
    }
  }

  public record ProducerResult<T>(T result, List<String> warnings) {
  }

  public List<String> stopOutputs(OutputProducer parent, boolean forceStop) {
    var warnings = new ArrayList<String>();
    for (var pipeline : lifecycleOutputs(parent, warnings)) {
      if (pipeline.isRunning()) {
        try {
          execute(pipeline, false, forceStop);
        } catch (IllegalStateException failure) {
          warnings.add(failure.getMessage());
        }
      }
    }
    return warnings;
  }

  /** A producer error must not prevent forced cleanup of its outputs or hide the original error. */
  public void forceStopAfterFailure(OutputProducer parent, Exception failure) {
    try {
      stopOutputs(parent, true).forEach(warning -> failure.addSuppressed(new IllegalStateException(warning)));
    } catch (RuntimeException cleanupFailure) {
      failure.addSuppressed(cleanupFailure);
    }
  }

  // A malformed output must not prevent operations on valid siblings. Edits still require strict resolution.
  private List<Pipeline> lifecycleOutputs(OutputProducer parent, List<String> warnings) {
    List<Pipeline> children;
    try {
      children = resources.managePipelines().getDb().findByManagingResource(parent.managingResource());
    } catch (StorageException failure) {
      warnings.add("Could not load managed outputs: " + failure.getMessage());
      return List.of();
    }
    return children.stream().filter(child -> {
      if (PipelineResourceManager.managedOutput(parent, child).isPresent()) {
        return true;
      }
      warnings.add("Invalid output pipeline " + (child == null ? "(missing)" : child.getPipelineId()));
      return false;
    }).toList();
  }

  /** Configuration changes remain transactional. */
  public List<Pipeline> transition(List<Pipeline> pipelines, boolean start) {
    var changed = new ArrayList<Pipeline>();
    try {
      for (var pipeline : pipelines) {
        if (pipeline.isRunning() != start) {
          execute(pipeline, start, false);
          changed.add(pipeline);
        }
      }
    } catch (RuntimeException failure) {
      rollback(changed, pipeline -> execute(pipeline, !start, false), failure);
      throw failure;
    }
    return changed;
  }

  private <T> void rollback(List<T> changes, Consumer<T> revert, Exception failure) {
    for (var change : changes.reversed()) {
      try {
        revert.accept(change);
      } catch (RuntimeException rollbackFailure) {
        failure.addSuppressed(rollbackFailure);
      }
    }
  }

  private void execute(Pipeline pipeline, boolean start, boolean forceStop) {
    var manager = new PipelineManager(resources);
    var id = pipeline.getPipelineId();
    try {
      var status = start ? manager.startPipeline(id, requests) : manager.stopPipeline(id, forceStop, requests);
      if (status.isSuccess()) {
        pipeline.setRunning(start);
        return;
      }
      var detail = status.getElementStatus().stream().filter(element -> !element.isSuccess())
          .map(PipelineElementStatus::getOptionalMessage).filter(Objects::nonNull).findFirst().orElse(status.getTitle());
      throw new IllegalStateException(Objects.toString(detail, pipeline.getName()));
    } catch (RuntimeException cause) {
      var action = start ? "start" : "stop";
      var name = Objects.toString(pipeline.getName(), id);
      var failure = new IllegalStateException("Could not " + action + " output " + name + ": " + cause.getMessage(),
          cause);
      try {
        var stored = manager.getPipeline(id);
        if (forceStop && !stored.isRunning()) {
          pipeline.setRunning(false);
          failure = new IllegalStateException("Output " + name + " marked stopped. Remote stop unconfirmed: "
              + cause.getMessage(), cause);
        } else {
          stored.setHealthStatus(PipelineHealthStatus.FAILURE);
          stored.setPipelineNotifications(List.of(failure.getMessage()));
          resources.managePipelines().getDb().updateElement(stored);
        }
      } catch (RuntimeException statusFailure) {
        failure.addSuppressed(statusFailure);
      }
      throw failure;
    }
  }
}
