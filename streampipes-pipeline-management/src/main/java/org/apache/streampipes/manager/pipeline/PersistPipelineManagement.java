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
import org.apache.streampipes.model.pipeline.PersistPipelineOwner;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementStatus;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.util.Cloner;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class PersistPipelineManagement {

  private static final Set<String> EDITING = ConcurrentHashMap.newKeySet();

  private final SpResourceManager resources;
  private final ExtensionServiceRequestManager requests;

  public PersistPipelineManagement(SpResourceManager resources, ExtensionServiceRequestManager requests) {
    this.resources = resources;
    this.requests = requests;
  }

  public ManagedOutputs describe(ManagedOutputs.Producer producer, boolean editable) {
    var pipelines = resolve(producer.parent());
    var outputs = producer.targets().stream().map(target -> new ManagedOutputs.Output(target, pipelines.stream()
        .filter(p -> target.streamId().equals(p.getStreams().getFirst().getElementId()))
        .map(ManagedOutputs.Sink::from).toList())).toList();
    return new ManagedOutputs(producer.revision(), producer.running(), editable, outputs);
  }

  /** Change a single sink, leaving the producer and every sibling running. */
  public void change(ManagedOutputs.Producer producer, ManagedOutputs.Change change, Consumer<List<String>> write) {
    var parent = producer.parent();
    if (change.revision() == null || !change.revision().equals(producer.revision())
        || !EDITING.add(parent.getElementId())) {
      throw new StorageConflictException("Outputs changed. Refresh before editing.");
    }
    try {
      var target = producer.targets().stream().filter(t -> t.key().equals(change.key())).findFirst()
          .orElseThrow(() -> new IllegalArgumentException("Unknown output stream"));
      var current = resolve(parent).stream()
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
      var ids = new ArrayList<>(parent.getPersistPipelineIds());
      if (remove) {
        ids.remove(change.id());
      } else if (add) {
        ids.add(configured.getFirst().getPipelineId());
      }
      replace(previous, configured, owner, producer.running(), ignored -> write.accept(ids));
    } finally {
      EDITING.remove(parent.getElementId());
    }
  }

  private List<Pipeline> configureChange(PersistPipelineOwner parent, ManagedOutputs.Target target,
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
    return configure(parent.getElementId(), source, List.of(sink), previous);
  }

  /** Accept only sink configuration. Runtime identities and stream connections belong to the server. */
  public List<Pipeline> configure(String parentId, SpDataStream output, List<DataSinkInvocation> sinks,
                                  List<Pipeline> previous) {
    if (parentId == null || parentId.isBlank()) {
      throw new IllegalArgumentException("A managed pipeline requires a parent resource ID");
    }
    var result = new ArrayList<Pipeline>();
    // A sink identity belongs to one producer and one output, even when several outputs use the same sink type.
    var existing = new HashMap<String, Pipeline>();
    for (var child : previous) {
      if (parentId.equals(child.getManagedBy())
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
      pipeline.setManagedBy(parentId);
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

  public List<Pipeline> resolve(PersistPipelineOwner parent) {
    return parent.getPersistPipelineIds().stream()
        .map(id -> lookup(parent, id)
            .orElseThrow(() -> new IllegalStateException("Missing or invalid output pipeline " + id)))
        .toList();
  }

  /** A broken reference should flag its owner without preventing other owners from loading. */
  public PipelineHealthStatus health(PersistPipelineOwner parent, boolean running) {
    var children = parent.getPersistPipelineIds().stream().map(id -> lookup(parent, id).orElse(null)).toList();
    return Pipeline.outputHealth(children, running);
  }

  public boolean hasOutput(PersistPipelineOwner parent, String id) {
    return parent.getPersistPipelineIds().contains(id) && lookup(parent, id).isPresent();
  }

  private Optional<Pipeline> lookup(PersistPipelineOwner parent, String id) {
    return PipelineResourceManager.ownedOutput(parent, resources.managePipelines().getDb().getElementById(id));
  }

  @FunctionalInterface
  public interface ParentWrite<T extends Exception> {
    void save(List<String> ids) throws T;
  }

  /** Store validated sink graphs and publish their ordered IDs through the normal parent write. */
  public <T extends Exception> void save(List<Pipeline> previous, List<Pipeline> configured, String actor,
                                         ParentWrite<T> parent) throws T {
    replace(previous, configured, actor, false, parent);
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
      parent.save(ids);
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
  public <T, X extends Exception> T startProducer(PersistPipelineOwner parent, ProducerStart<T, X> producer) throws X {
    var started = transition(resolve(parent), true);
    try {
      return producer.start();
    } catch (Exception failure) {
      rollback(started, pipeline -> execute(pipeline, false), failure);
      throw failure;
    }
  }

  public List<Pipeline> transition(List<Pipeline> pipelines, boolean start) {
    var changed = new ArrayList<Pipeline>();
    try {
      for (var pipeline : pipelines) {
        if (pipeline.isRunning() != start) {
          execute(pipeline, start);
          changed.add(pipeline);
        }
      }
    } catch (RuntimeException failure) {
      rollback(changed, pipeline -> execute(pipeline, !start), failure);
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

  private void execute(Pipeline pipeline, boolean start) {
    var manager = new PipelineManager(resources);
    var id = pipeline.getPipelineId();
    try {
      var status = start ? manager.startPipeline(id, requests) : manager.stopPipeline(id, false, requests);
      if (status.isSuccess()) {
        pipeline.setRunning(start);
        return;
      }
      var detail = status.getElementStatus().stream().filter(element -> !element.isSuccess())
          .map(PipelineElementStatus::getOptionalMessage).filter(Objects::nonNull).findFirst().orElse(status.getTitle());
      throw new IllegalStateException(Objects.toString(detail, pipeline.getName()));
    } catch (RuntimeException cause) {
      var failure = new IllegalStateException("Output sink " + pipeline.getName() + ": " + cause.getMessage(), cause);
      try {
        var stored = manager.getPipeline(id);
        stored.setHealthStatus(PipelineHealthStatus.FAILURE);
        stored.setPipelineNotifications(List.of(failure.getMessage()));
        resources.managePipelines().getDb().updateElement(stored);
      } catch (RuntimeException statusFailure) {
        failure.addSuppressed(statusFailure);
      }
      throw failure;
    }
  }
}
