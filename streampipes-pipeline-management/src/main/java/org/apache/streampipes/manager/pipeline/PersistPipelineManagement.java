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
import org.apache.streampipes.manager.execution.PipelineExecutor;
import org.apache.streampipes.manager.matching.PipelineVerificationHandlerV2;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.PersistPipeline;
import org.apache.streampipes.model.pipeline.PipelineElementStatus;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.util.Cloner;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.resource.management.secret.SecretProvider;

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
  public List<PersistPipeline> configure(SpDataStream output, List<DataSinkInvocation> sinks,
                                         List<PersistPipeline> previous) {
    var result = new ArrayList<PersistPipeline>();
    var used = new HashSet<String>();
    for (var requested : sinks) {
      var pipeline = build(output, requested, true);
      var sink = pipeline.getActions().getFirst();
      var existing = previous.stream().filter(p -> p.getActions().stream().anyMatch(a ->
          Objects.equals(a.getElementId(), requested.getElementId()) && a.getAppId().equals(requested.getAppId())))
          .findFirst();
      if (existing.isPresent() && used.add(existing.get().getPipelineId())) {
        pipeline.setPipelineId(existing.get().getPipelineId());
        sink.setElementId(requested.getElementId());
      } else {
        pipeline.setPipelineId(UUID.randomUUID().toString());
      }
      SecretProvider.getEncryptionService().apply(pipeline);
      result.add(pipeline);
    }
    return result;
  }

  public DataSinkInvocation prepareSink(SpDataStream output, DataSinkInvocation requested) {
    return build(output, requested, false).getActions().getFirst();
  }

  private PersistPipeline build(SpDataStream output, DataSinkInvocation requested, boolean requireComplete) {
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
    var pipeline = new PersistPipeline();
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

  public List<PersistPipeline> transition(List<PersistPipeline> pipelines, String permissionResourceId, boolean start) {
    var changed = new ArrayList<PersistPipeline>();
    try {
      for (var pipeline : pipelines) {
        if (pipeline.isRunning() != start) {
          execute(pipeline, permissionResourceId, start);
          changed.add(pipeline);
        }
      }
    } catch (RuntimeException failure) {
      for (var pipeline : changed.reversed()) {
        try {
          execute(pipeline, permissionResourceId, !start);
        } catch (RuntimeException rollbackFailure) {
          failure.addSuppressed(rollbackFailure);
        }
      }
      throw failure;
    }
    return changed;
  }

  private void execute(PersistPipeline pipeline, String permissionResourceId, boolean start) {
    var executor = new PipelineExecutor(pipeline, requests, resources);
    try {
      var status = start ? executor.startPipeline(permissionResourceId)
          : executor.stopPipeline(false, permissionResourceId);
      if (!status.isSuccess()) {
        var detail = status.getElementStatus().stream().filter(element -> !element.isSuccess())
            .map(PipelineElementStatus::getOptionalMessage).filter(Objects::nonNull).findFirst().orElse(status.getTitle());
        throw new IllegalStateException("Output sink " + pipeline.getName() + ": " + detail);
      }
      pipeline.setHealthStatus(PipelineHealthStatus.OK);
      pipeline.setPipelineNotifications(List.of());
    } catch (RuntimeException failure) {
      SecretProvider.getEncryptionService().apply(pipeline);
      pipeline.setHealthStatus(PipelineHealthStatus.FAILURE);
      pipeline.setPipelineNotifications(List.of(Objects.toString(failure.getMessage(), pipeline.getName())));
      throw failure;
    }
  }
}
