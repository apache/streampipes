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
import org.apache.streampipes.manager.storage.PipelineStorageService;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.PersistPipelineOwner;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementStatus;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.util.Cloner;
import org.apache.streampipes.resource.management.SpResourceManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class PersistPipelineManagement {

  private final SpResourceManager resources;
  private final ExtensionServiceRequestManager requests;

  public PersistPipelineManagement(SpResourceManager resources, ExtensionServiceRequestManager requests) {
    this.resources = resources;
    this.requests = requests;
  }

  /** Accept only sink configuration. Runtime identities and stream connections belong to the server. */
  public List<Pipeline> configure(String parentId, SpDataStream output, List<DataSinkInvocation> sinks,
                                  List<Pipeline> previous) {
    if (parentId == null || parentId.isBlank()) {
      throw new IllegalArgumentException("A managed pipeline requires a parent resource ID");
    }
    var result = new ArrayList<Pipeline>();
    var used = new HashSet<String>();
    for (var requested : sinks) {
      var pipeline = build(output, requested, true);
      var sink = pipeline.getActions().getFirst();
      var existing = previous.stream().filter(p -> p.getActions().stream().anyMatch(a ->
          Objects.equals(a.getElementId(), requested.getElementId()) && a.getAppId().equals(requested.getAppId())))
          .findFirst();
      if (existing.isPresent() && used.add(existing.get().getPipelineId())) {
        pipeline.setPipelineId(existing.get().getPipelineId());
        pipeline.setRev(existing.get().getRev());
        pipeline.setCreatedAt(existing.get().getCreatedAt());
        pipeline.setCreatedByUser(existing.get().getCreatedByUser());
        sink.setElementId(requested.getElementId());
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
    var streamIds = parent.outputStreamIds();
    return parent.getPersistPipelineIds().stream().map(id -> {
      var pipeline = resources.managePipelines().getDb().getElementById(id);
      if (pipeline == null || pipeline.getManagedBy() == null || !pipeline.getManagedBy().equals(parent.getElementId())
          || pipeline.getStreams().size() != 1
          || pipeline.getStreams().getFirst().getElementId() == null
          || !streamIds.contains(pipeline.getStreams().getFirst().getElementId())) {
        throw new IllegalStateException("Missing or invalid output pipeline " + id);
      }
      return pipeline;
    }).toList();
  }

  @FunctionalInterface
  public interface ParentWrite<T extends Exception> {
    void save(List<String> ids) throws T;
  }

  /** Store validated sink graphs and publish their ordered IDs through the normal parent write. */
  public <T extends Exception> void save(List<Pipeline> previous, List<Pipeline> configured, String actor,
                                         ParentWrite<T> parent) throws T {
    var ids = configured.stream().map(Pipeline::getPipelineId).toList();
    var undo = new ArrayList<Runnable>();
    try {
      for (var pipeline : configured) {
        var db = resources.managePipelines().getDb();
        var storage = new PipelineStorageService(db, pipeline);
        if (pipeline.getRev() == null) {
          new PipelineManager(resources).addPipeline(actor, pipeline);
          undo.add(() -> resources.managePipelines().delete(pipeline.getPipelineId()));
        } else {
          var original = previous.stream().filter(p -> p.getPipelineId().equals(pipeline.getPipelineId()))
              .findFirst().orElseThrow();
          // A parent stop can advance the pipeline revision after configuration was validated.
          pipeline.setRev(original.getRev());
          storage.updatePipeline();
          var revision = db.getElementById(pipeline.getPipelineId()).getRev();
          undo.add(() -> {
            original.setRev(revision);
            db.updateElement(original);
          });
        }
      }
      parent.save(ids);
    } catch (Exception failure) {
      for (var revert : undo.reversed()) {
        try {
          revert.run();
        } catch (RuntimeException rollbackFailure) {
          failure.addSuppressed(rollbackFailure);
        }
      }
      throw failure;
    }
    previous.stream().map(Pipeline::getPipelineId).filter(id -> !ids.contains(id))
        .forEach(id -> resources.managePipelines().delete(id));
  }

  public List<Pipeline> transition(List<Pipeline> pipelines, boolean start) {
    var changed = new ArrayList<Pipeline>();
    try {
      for (var pipeline : pipelines) {
        if (pipeline.isRunning() != start) {
          execute(pipeline, start);
          pipeline.setRunning(start);
          changed.add(pipeline);
        }
      }
    } catch (RuntimeException failure) {
      for (var pipeline : changed.reversed()) {
        try {
          execute(pipeline, !start);
          pipeline.setRunning(!start);
        } catch (RuntimeException rollbackFailure) {
          failure.addSuppressed(rollbackFailure);
        }
      }
      throw failure;
    }
    return changed;
  }

  private void execute(Pipeline pipeline, boolean start) {
    var manager = new PipelineManager(resources);
    var id = pipeline.getPipelineId();
    try {
      var status = start ? manager.startPipeline(id, requests) : manager.stopPipeline(id, false, requests);
      if (status.isSuccess()) {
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
