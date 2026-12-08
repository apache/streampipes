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
import org.apache.streampipes.resource.management.topology.finding.TopologyFindingRule;
import org.apache.streampipes.resource.management.topology.finding.TopologyFindingService;
import org.apache.streampipes.resource.management.topology.finding.core.BrokenChainRule;
import org.apache.streampipes.resource.management.topology.finding.core.ChartOnMissingDataRule;
import org.apache.streampipes.resource.management.topology.finding.core.OrphanedDatasetRule;
import org.apache.streampipes.resource.management.topology.finding.core.SharedEndpointRule;
import org.apache.streampipes.resource.management.topology.finding.core.StaleDatasetRule;
import org.apache.streampipes.resource.management.topology.finding.core.UnusedAdapterRule;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Wires the topology: the core contributors and the service that combines them with every other
 * {@link TopologyContributor} bean, e.g. from projects extending StreamPipes, and the core finding rules
 * together with every other {@link TopologyFindingRule} bean.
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

  @Bean
  public TopologyFindingRule brokenChainRule() {
    return new BrokenChainRule();
  }

  @Bean
  public TopologyFindingRule staleDatasetRule() {
    return new StaleDatasetRule();
  }

  @Bean
  public TopologyFindingRule chartOnMissingDataRule() {
    return new ChartOnMissingDataRule();
  }

  @Bean
  public TopologyFindingRule sharedEndpointRule() {
    return new SharedEndpointRule();
  }

  @Bean
  public TopologyFindingRule unusedAdapterRule() {
    return new UnusedAdapterRule();
  }

  @Bean
  public TopologyFindingRule orphanedDatasetRule() {
    return new OrphanedDatasetRule();
  }

  @Bean
  public TopologyFindingService topologyFindingService(TopologyService topologyService,
                                                       List<TopologyFindingRule> rules) {
    return new TopologyFindingService(topologyService, rules);
  }
}
