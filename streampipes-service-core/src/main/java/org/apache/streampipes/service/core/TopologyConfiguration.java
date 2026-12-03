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

package org.apache.streampipes.service.core;

import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.resource.management.topology.TopologyService;
import org.apache.streampipes.resource.management.topology.core.AdapterTopologyContributor;
import org.apache.streampipes.resource.management.topology.core.ChartTopologyContributor;
import org.apache.streampipes.resource.management.topology.core.DashboardTopologyContributor;
import org.apache.streampipes.resource.management.topology.core.DatasetTopologyContributor;
import org.apache.streampipes.resource.management.topology.core.EndpointTopologyContributor;
import org.apache.streampipes.resource.management.topology.core.PipelineTopologyContributor;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Wires the topology: the core contributors and the service that combines them with every other
 * {@link TopologyContributor} bean, e.g. from projects extending StreamPipes.
 */
@Configuration
public class TopologyConfiguration {

  @Bean
  public TopologyContributor endpointTopologyContributor(IEndpointResolutionStorage endpointResolutionStorage) {
    return new EndpointTopologyContributor(endpointResolutionStorage);
  }

  @Bean
  public TopologyContributor adapterTopologyContributor(SpResourceManager resourceManager) {
    return new AdapterTopologyContributor(resourceManager.manageAdapters().getDb());
  }

  @Bean
  public TopologyContributor pipelineTopologyContributor(SpResourceManager resourceManager) {
    return new PipelineTopologyContributor(
        resourceManager.managePipelines().getDb(), resourceManager.manageDataLakeMeasures().getDb());
  }

  @Bean
  public TopologyContributor datasetTopologyContributor(SpResourceManager resourceManager) {
    return new DatasetTopologyContributor(resourceManager.manageDataLakeMeasures().getDb());
  }

  @Bean
  public TopologyContributor chartTopologyContributor(SpResourceManager resourceManager) {
    return new ChartTopologyContributor(
        resourceManager.manageCharts().getDb(), resourceManager.manageDataLakeMeasures().getDb());
  }

  @Bean
  public TopologyContributor dashboardTopologyContributor(SpResourceManager resourceManager) {
    return new DashboardTopologyContributor(resourceManager.manageDashboards().getDb());
  }

  @Bean
  public TopologyCacheInvalidation topologyCacheInvalidation(TopologyService topologyService) {
    return new TopologyCacheInvalidation(topologyService);
  }

  @Bean
  public TopologyService topologyService(List<TopologyContributor> contributors, SpResourceManager resourceManager) {
    return new TopologyService(contributors, () -> resourceManager.manageAssets().findAll());
  }
}
