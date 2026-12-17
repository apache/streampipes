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
import org.apache.streampipes.manager.pipeline.update.EventSchemaChangeDetector;
import org.apache.streampipes.manager.pipeline.update.PipelineUpdateCoordinator;
import org.apache.streampipes.manager.storage.PipelineStorageService;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.OutputProducer;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementStatus;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.util.Cloner;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.exceptions.StorageException;

import org.springframework.util.function.SingletonSupplier;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public class ManagedOutputService {

  private final SpResourceManager resources;
  private final SingletonSupplier<PipelineManager> pipelineManager;
  private final ExtensionServiceRequestManager requests;

  public ManagedOutputService(SpResourceManager resources, ExtensionServiceRequestManager requests) {
    this.resources = resources;
    this.pipelineManager = SingletonSupplier.of(() -> new PipelineManager(resources));
    this.requests = requests;
  }

  public ManagedOutputs describe(OutputProducer producer, List<ManagedOutputs.Target> targets, boolean editable) {
    var pipelines = load(producer);
    var valid = pipelines.stream().filter(p -> isManagedOutput(producer, p)).toList();
    var outputs = targets.stream().map(target -> new ManagedOutputs.Output(target, valid.stream()
        .filter(p -> target.streamId().equals(p.getStreams().getFirst().getElementId()))
        .map(ManagedOutputs.Sink::from).toList())).toList();
    return new ManagedOutputs(revision(producer, pipelines), producer.isRunning(),
        editable && valid.size() == pipelines.size(), outputs);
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
      var original = existing.get(requested.getElementId());
      boolean updating = original != null && original.getActions().getFirst().getAppId().equals(requested.getAppId());
      boolean migrating = updating && EventSchemaChangeDetector.hasChanged(
          original.getStreams().getFirst().getEventSchema(), output.getEventSchema());
      var pipeline = build(output, requested, migrating ? Mode.MIGRATE : Mode.SAVE);
      if (updating) {
        existing.remove(requested.getElementId());
        if (pipeline.isValid()) {
          pipeline.setHealthStatus(PipelineHealthStatus.OK);
        }
        pipeline.setPipelineId(original.getPipelineId());
        pipeline.setRev(original.getRev());
        pipeline.setCreatedAt(original.getCreatedAt());
        pipeline.setCreatedByUser(original.getCreatedByUser());
        pipeline.getActions().getFirst().setElementId(requested.getElementId());
        DatasetSinkRetargeting.unbindRetargetedSinks(original, pipeline);
      }
      pipeline.setManagedBy(managingResource);
      result.add(pipeline);
    }
    return result;
  }

  public DataSinkInvocation prepareSink(SpDataStream output, DataSinkInvocation requested) {
    return build(output, requested, Mode.PREVIEW).getActions().getFirst();
  }

  private enum Mode {
    PREVIEW, SAVE, MIGRATE
  }

  private Pipeline build(SpDataStream output, DataSinkInvocation requested, Mode mode) {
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
    var verifier = new PipelineVerificationHandlerV2(resources.getServiceDiscovery(), pipeline, requests);
    var validation = verifier.verifyPipeline();
    var modified = verifier.makeModifiedPipeline(validation);
    if (mode == Mode.MIGRATE && !PipelineUpdateCoordinator.applyMigrationStatus(pipeline, validation, "Data stream")) {
      return pipeline;
    }
    if (!validation.isPipelineValid() || (mode != Mode.PREVIEW && !modified.allPipelineElementsValid())) {
      throw new IllegalArgumentException("Invalid output configuration for " + sink.getName());
    }
    return pipeline;
  }

  /** Include child revisions because starting and stopping sinks updates their stored state. */
  public String revision(OutputProducer producer, List<Pipeline> pipelines) {
    var snapshot = producer.getRev() + ":" + versions(pipelines);
    return UUID.nameUUIDFromBytes(snapshot.getBytes(StandardCharsets.UTF_8)).toString();
  }

  private List<Pipeline> load(OutputProducer producer) {
    // A deleted pipeline (for example during reset) is dropped on the next save.
    return producer.getManagedPipelineIds().stream().distinct()
        .map(id -> resources.managePipelines().getDb().getElementById(id))
        .filter(Objects::nonNull).toList();
  }

  public List<Pipeline> resolve(OutputProducer parent) {
    var children = load(parent);
    for (var child : children) {
      if (!isManagedOutput(parent, child)) {
        throw new IllegalStateException("Invalid output pipeline " + child.getPipelineId());
      }
    }
    return children;
  }

  /** Only a direct one-stream, one-sink graph on this producer can be managed as an output. */
  private static boolean isManagedOutput(OutputProducer parent, Pipeline pipeline) {
    if (pipeline == null || !parent.managingResource().equals(pipeline.getManagedBy())
        || pipeline.getActions() == null || pipeline.getActions().size() != 1 || pipeline.getActions().getFirst() == null
        || pipeline.getSepas() == null || !pipeline.getSepas().isEmpty()
        || pipeline.getStreams() == null || pipeline.getStreams().size() != 1 || pipeline.getStreams().getFirst() == null) {
      return false;
    }
    var source = pipeline.getStreams().getFirst().getElementId();
    return source != null && parent.outputStreamIds().contains(source);
  }

  private List<String> versions(List<Pipeline> pipelines) {
    return pipelines.stream().map(p -> p.getPipelineId() + ":" + p.getRev()).sorted().toList();
  }

  @FunctionalInterface
  public interface ParentWrite<T extends Exception> {
    void save() throws T;
  }

  /** Stage new sinks before committing the parent so a failed addition cannot discard existing bindings. */
  public <T extends Exception> void save(OutputProducer producer, List<Pipeline> previous, List<Pipeline> configured,
                                        String actor, ParentWrite<T> parent) throws T {
    prepareUpdate(producer, previous);
    var created = new ArrayList<String>();
    var ids = new ArrayList<String>();
    try {
      for (var pipeline : configured) {
        if (pipeline.getRev() == null) {
          var id = pipelineManager.obtain().addPipeline(actor, pipeline);
          created.add(id);
          ids.add(id);
        } else {
          ids.add(pipeline.getPipelineId());
        }
      }
      producer.setManagedPipelineIds(ids);
      parent.save();
    } catch (Exception failure) {
      producer.setManagedPipelineIds(previous.stream().map(Pipeline::getPipelineId).toList());
      for (var id : created) {
        try {
          resources.managePipelines().delete(id);
        } catch (RuntimeException cleanupFailure) {
          failure.addSuppressed(cleanupFailure);
        }
      }
      throw failure;
    }
  }

  /** Check the snapshot before writing the producer. A sink can run even when its producer is stopped. */
  public void prepareUpdate(OutputProducer producer, List<Pipeline> previous) {
    var db = resources.managePipelines().getDb();
    // Check only the stored snapshot. The incoming producer can contain client-supplied IDs.
    for (var child : previous) {
      var current = db.getElementById(child.getPipelineId());
      if (current == null || !producer.managingResource().equals(current.getManagedBy())
          || !Objects.equals(current.getRev(), child.getRev())) {
        throw new StorageConflictException("Outputs changed. Refresh before editing.");
      }
    }
    for (var child : previous) {
      if (child.isRunning()) {
        execute(child, false, false);
        child.setRev(db.getElementById(child.getPipelineId()).getRev());
      }
    }
  }

  /** Migrate each sink independently after the producer and its streams have been saved. */
  public List<String> migrate(List<Pipeline> previous, List<Pipeline> configured) {
    var db = resources.managePipelines().getDb();
    var obsolete = previous.stream().collect(Collectors.toMap(Pipeline::getPipelineId, p -> p));
    var warnings = new ArrayList<String>();
    var failures = new ArrayList<RuntimeException>();
    for (var pipeline : configured) {
      var original = obsolete.remove(pipeline.getPipelineId());
      if (original == null) {
        continue;
      }
      try {
        pipeline.setRev(original.getRev());
        new PipelineStorageService(db, pipeline).updatePipeline();
        if (!pipeline.isValid()) {
          warnings.addAll(pipeline.getPipelineNotifications());
        }
      } catch (RuntimeException failure) {
        var message = "Could not migrate output " + pipeline.getName() + ": " + failure.getMessage();
        warnings.add(message);
        original.setValid(false);
        original.setHealthStatus(PipelineHealthStatus.REQUIRES_ATTENTION);
        original.setPipelineNotifications(List.of(message));
        try {
          db.updateElement(original);
        } catch (RuntimeException statusFailure) {
          failure.addSuppressed(statusFailure);
          failures.add(failure);
        }
      }
    }
    for (var id : obsolete.keySet()) {
      try {
        resources.managePipelines().delete(id);
      } catch (RuntimeException failure) {
        failures.add(new StorageException("Could not remove output " + id, failure));
      }
    }
    // A stale sink could restart if its invalid state or removal was not persisted.
    if (!failures.isEmpty()) {
      var error = new StorageException("Could not safely finish output migration: " + failures.getFirst().getMessage(),
          failures.getFirst());
      failures.stream().skip(1).forEach(error::addSuppressed);
      throw error;
    }
    return warnings;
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
      if (!pipeline.isValid()) {
        warnings.add("Skipped invalid output " + pipeline.getName());
      } else if (!pipeline.isRunning()) {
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
      for (var pipeline : started.reversed()) {
        try {
          execute(pipeline, false, false);
        } catch (RuntimeException stopFailure) {
          failure.addSuppressed(stopFailure);
        }
      }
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
    var children = new ArrayList<Pipeline>();
    for (var id : parent.getManagedPipelineIds().stream().distinct().toList()) {
      try {
        var child = resources.managePipelines().getDb().getElementById(id);
        if (isManagedOutput(parent, child)) {
          children.add(child);
        } else {
          warnings.add("Invalid output pipeline " + id);
        }
      } catch (StorageException failure) {
        warnings.add("Could not load output " + id + ": " + failure.getMessage());
      }
    }
    return children;
  }

  private void execute(Pipeline pipeline, boolean start, boolean forceStop) {
    var manager = pipelineManager.obtain();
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
