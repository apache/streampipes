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

import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.endpoint.EndpointResolutionClient;
import org.apache.streampipes.manager.endpoint.EndpointResolutionDispatcher;
import org.apache.streampipes.manager.endpoint.EndpointResolutionManager;
import org.apache.streampipes.manager.execution.endpoint.ExtensionsServiceEndpointGenerator;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.resource.management.topology.TopologyService;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the resolution of external endpoints of adapters and pipeline sinks.
 */
@Configuration
public class EndpointResolutionConfiguration {

  @Bean
  public EndpointResolutionManager endpointResolutionManager(IEndpointResolutionStorage endpointResolutionStorage,
                                                             SpResourceManager resourceManager,
                                                             ISpServiceDiscovery serviceDiscovery,
                                                             ExtensionServiceRequestManager requestManager) {
    return new EndpointResolutionManager(
        endpointResolutionStorage,
        resourceManager.manageAdapters().getDb(),
        resourceManager.managePipelines().getDb(),
        new ExtensionsServiceEndpointGenerator(serviceDiscovery),
        new EndpointResolutionClient(requestManager, resourceManager),
        Clock.systemUTC()
    );
  }

  /**
   * Resolved endpoints are part of the topology, so its snapshot is dropped after each resolution.
   */
  @Bean(destroyMethod = "close")
  public EndpointResolutionDispatcher endpointResolutionDispatcher(EndpointResolutionManager manager,
                                                                   TopologyService topologyService) {
    return new EndpointResolutionDispatcher(manager, topologyService::invalidate);
  }
}
