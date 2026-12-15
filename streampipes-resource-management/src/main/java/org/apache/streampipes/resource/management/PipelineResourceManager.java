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
package org.apache.streampipes.resource.management;

import org.apache.streampipes.model.pipeline.OutputProducer;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.pipeline.PipelineSummaryDto;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

public class PipelineResourceManager extends CrudResourceManager<Pipeline, IPipelineStorage> {

  public PipelineResourceManager(IPipelineStorage pipelineStorage,
                                 PermissionResourceManager permissionResourceManager,
                              ResourceDeletionManager resourceDeletionManager) {
    super(pipelineStorage, Pipeline.class, permissionResourceManager, resourceDeletionManager);
  }

  public static boolean isIndependent(Pipeline pipeline) {
    return !pipeline.isManaged();
  }

  /** Only a direct one-stream, one-sink graph on this producer can be managed as an output. */
  public static Optional<Pipeline> ownedOutput(OutputProducer parent, Pipeline pipeline) {
    return Optional.ofNullable(pipeline)
        .filter(p -> !isIndependent(p) && p.getManagedBy().equals(parent.pipelineOwner()))
        .filter(p -> p.getActions() != null && p.getActions().size() == 1 && p.getActions().getFirst() != null)
        .filter(p -> p.getSepas() != null && p.getSepas().isEmpty())
        .filter(p -> p.getStreams() != null && p.getStreams().size() == 1 && p.getStreams().getFirst() != null)
        .filter(p -> {
          var source = p.getStreams().getFirst().getElementId();
          return source != null && parent.outputStreamIds().contains(source);
        });
  }

  public static PipelineHealthStatus outputHealth(OutputProducer producer, boolean running, List<Pipeline> outputs) {
    if (outputs.stream().anyMatch(p -> ownedOutput(producer, p).isEmpty())) {
      return PipelineHealthStatus.FAILURE;
    }
    return Pipeline.outputHealth(outputs, running);
  }

  public ResourceSummaryDto<PipelineSummaryDto> getSummary(Authentication auth) {
    var pipelines = findAll()
        .stream()
        .filter(PipelineResourceManager::isIndependent)
        .filter(pipeline -> permissionEvaluator.hasPermission(auth, pipeline.getElementId(), "READ"))
        .map(pipeline -> new PipelineSummaryDto(
            pipeline.getElementId(),
            pipeline.getName(),
            pipeline.getDescription(),
            pipeline.getCreatedAt(),
            pipeline.isRunning(),
            pipeline.getHealthStatus(),
            pipeline.getPipelineNotifications(),
            pipeline.isValid()))
        .toList();

    return new ResourceSummaryDto<>(pipelines, pipelines.size());
  }
}
