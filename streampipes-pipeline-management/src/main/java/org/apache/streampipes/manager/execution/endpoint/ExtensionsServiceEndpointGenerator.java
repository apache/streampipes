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
package org.apache.streampipes.manager.execution.endpoint;

import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.loadbalance.LoadManager;
import org.apache.streampipes.loadbalance.placement.ExtensionPlacement;
import org.apache.streampipes.loadbalance.placement.PlacementRequest;
import org.apache.streampipes.manager.api.extensions.IExtensionsServiceEndpointGenerator;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Set;

public class ExtensionsServiceEndpointGenerator implements IExtensionsServiceEndpointGenerator {

  private static final Logger LOG =
      LoggerFactory.getLogger(ExtensionsServiceEndpointGenerator.class);

  private final ISpServiceDiscovery serviceDiscovery;

  public ExtensionsServiceEndpointGenerator(ISpServiceDiscovery serviceDiscovery) {
    this.serviceDiscovery = serviceDiscovery;
  }

  public SpServiceRegistration selectService(String appId,
                               SpServiceUrlProvider spServiceUrlProvider,
                               Set<SpServiceTag> customServiceTags)
      throws NoServiceEndpointsAvailableException {
    return selectService(PlacementRequest.of(appId, spServiceUrlProvider, customServiceTags));
  }

  /**
   * Selects a service for the request. Prefer this over the tag-based variant where the element is
   * at hand, because the request also carries the owner of the resource.
   */
  public SpServiceRegistration selectService(PlacementRequest request)
      throws NoServiceEndpointsAvailableException {
    var candidates = ExtensionPlacement.candidates(serviceDiscovery.findAll(), request);

    // Without load balancing, this is the first candidate
    var service = candidates.isEmpty() ? null : LoadManager.allocation(candidates, Collections.emptyList());
    if (service == null) {
      LOG.warn("Could not find any service endpoints for serviceTag {}, desired service tags {}",
          request.elementTag().asString(),
          request.desiredTags().stream().map(SpServiceTag::asString).toList());
      throw new NoServiceEndpointsAvailableException(request.noServiceMessage());
    }
    return service;
  }
}
