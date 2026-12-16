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

import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.OutputProducer;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.pipeline.PipelineSummaryDto;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class PipelineResourceManager extends CrudResourceManager<Pipeline, IPipelineStorage> {

  public PipelineResourceManager(IPipelineStorage pipelineStorage,
                                 PermissionResourceManager permissionResourceManager,
                              ResourceDeletionManager resourceDeletionManager) {
    super(pipelineStorage, Pipeline.class, permissionResourceManager, resourceDeletionManager);
  }

  public static Map<ManagingResource, List<Pipeline>> groupedOutputs(IPipelineStorage storage,
                                                                     List<? extends OutputProducer> parents) {
    var owners = parents.stream().map(OutputProducer::managingResource).toList();
    return storage.findByManagingResources(owners).stream().collect(Collectors.groupingBy(Pipeline::getManagedBy));
  }

  /** Only a direct one-stream, one-sink graph on this producer can be managed as an output. */
  public static boolean isManagedOutput(OutputProducer parent, Pipeline pipeline) {
    if (pipeline == null || !parent.managingResource().equals(pipeline.getManagedBy())
        || pipeline.getActions() == null || pipeline.getActions().size() != 1 || pipeline.getActions().getFirst() == null
        || pipeline.getSepas() == null || !pipeline.getSepas().isEmpty()
        || pipeline.getStreams() == null || pipeline.getStreams().size() != 1 || pipeline.getStreams().getFirst() == null) {
      return false;
    }
    var source = pipeline.getStreams().getFirst().getElementId();
    return source != null && parent.outputStreamIds().contains(source);
  }

  public static PipelineHealthStatus outputHealth(OutputProducer producer, List<Pipeline> outputs) {
    return outputs.stream().anyMatch(p -> !isManagedOutput(producer, p)
        || !p.isValid() || p.getHealthStatus() == PipelineHealthStatus.FAILURE)
        ? PipelineHealthStatus.FAILURE : PipelineHealthStatus.OK;
  }

  public ResourceSummaryDto<PipelineSummaryDto> getSummary(Authentication auth) {
    var pipelines = findAll()
        .stream()
        .filter(pipeline -> permissionEvaluator.hasPermission(auth, pipeline.getElementId(), "READ"))
        .map(pipeline -> new PipelineSummaryDto(
            pipeline.getElementId(),
            pipeline.getName(),
            pipeline.getDescription(),
            pipeline.getCreatedAt(),
            pipeline.isRunning(),
            pipeline.getHealthStatus(),
            pipeline.getPipelineNotifications(),
            pipeline.isValid(),
            pipeline.getManagedBy()))
        .toList();

    return new ResourceSummaryDto<>(pipelines, pipelines.size());
  }
}
