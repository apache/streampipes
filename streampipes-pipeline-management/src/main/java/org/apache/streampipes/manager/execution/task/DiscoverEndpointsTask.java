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

package org.apache.streampipes.manager.execution.task;

import org.apache.streampipes.loadbalance.LoadManager;
import org.apache.streampipes.loadbalance.placement.PlacementRequest;
import org.apache.streampipes.loadbalance.unit.PipelineElementPartitioner;
import org.apache.streampipes.manager.execution.PipelineExecutionInfo;
import org.apache.streampipes.model.api.EndpointSelectable;
import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.base.NamedStreamPipesEntity;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementStatus;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class DiscoverEndpointsTask implements PipelineExecutionTask {

  private final ISpServiceDiscovery serviceDiscovery;

  public DiscoverEndpointsTask(ISpServiceDiscovery serviceDiscovery) {
    this.serviceDiscovery = serviceDiscovery;
  }

  @Override
  public void executeTask(Pipeline pipeline,
                          PipelineExecutionInfo executionInfo) {
    for (PipelineElementPartitioner.ResourceUnitWithServices unit : PipelineElementPartitioner.partitionPipeline(pipeline, serviceDiscovery).getResourceUnits()){
      SpServiceRegistration service = LoadManager.allocation(unit.getCompatibleServices(), pipeline.getLabels());
      if (Objects.nonNull(service)) {
        unit.getResourceUnit().getElements().forEach(el -> {
          applyEndpointAndPipeline(pipeline.getPipelineId(), el, service);
        });
      } else {
        unit.getResourceUnit().getElements().forEach(executionInfo::addFailedPipelineElement);
      }
    }

    var failedServices = executionInfo.getFailedServices();
    if (!executionInfo.getFailedServices().isEmpty()) {
      List<PipelineElementStatus> pe = failedServices
          .stream()
          .map(fs -> new PipelineElementStatus(fs.getElementId(), fs.getName(), false, noServiceMessage(fs)))
          .collect(Collectors.toList());
      var status = new PipelineOperationStatus(pipeline.getPipelineId(),
          pipeline.getName(),
          "Could not start pipeline " + pipeline.getName() + ".",
          pe);
      executionInfo.setPipelineOperationStatus(status);
    }
  }

  private String noServiceMessage(NamedStreamPipesEntity failedElement) {
    if (failedElement instanceof InvocableStreamPipesEntity pipelineElement) {
      return PlacementRequest.forPipelineElement(pipelineElement).noServiceMessage();
    }
    return "No active extensions service found which provides this pipeline element";
  }

  private void applyEndpointAndPipeline(String pipelineId,
                                        EndpointSelectable pipelineElement,
                                        SpServiceRegistration service) {
    pipelineElement.setSelectedEndpointUrl(service.getServiceUrl());
    pipelineElement.setSelectedServiceId(service.getSvcId());
    pipelineElement.setCorrespondingPipeline(pipelineId);
  }
}
