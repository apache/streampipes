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

package org.apache.streampipes.loadbalance.placement;

import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceStatus;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The single place that decides on which extensions services an adapter or pipeline element may run.
 * Start, recovery, load balancing and design-time requests all select from the services returned
 * here, so that a restriction to service tags holds in every path.
 */
public final class ExtensionPlacement {

  private ExtensionPlacement() {
  }

  /**
   * The healthy services the request can be placed on, in the order of the given services.
   */
  public static List<SpServiceRegistration> candidates(List<SpServiceRegistration> services,
                                                       PlacementRequest request) {
    if (services == null) {
      return List.of();
    }
    return services.stream()
        .filter(service -> service != null && service.getStatus() != SpServiceStatus.UNHEALTHY)
        .filter(service -> canRunOn(service, request))
        .toList();
  }

  /**
   * Whether the service provides the element and fulfils its placement, regardless of its health.
   * The desired tags are a hard constraint: a service must carry all of them.
   */
  public static boolean canRunOn(SpServiceRegistration service,
                                 PlacementRequest request) {
    if (service == null || service.getTags() == null || !invalidTags(request).isEmpty()) {
      return false;
    }
    var serviceTags = service.getTags();
    return serviceTags.contains(request.elementTag())
        && serviceTags.containsAll(request.desiredTags())
        && mayUse(request.ownerSid(), service);
  }

  /**
   * Desired tags which are not user-defined service tags. Only tags with the prefix
   * {@link SpServiceTagPrefix#CUSTOM} may be used to restrict a placement; a request with any other
   * tag is not placed at all instead of falling back to an unrestricted placement.
   */
  public static Set<SpServiceTag> invalidTags(PlacementRequest request) {
    return request.desiredTags().stream()
        .filter(tag -> tag.getPrefix() != SpServiceTagPrefix.CUSTOM)
        .collect(Collectors.toSet());
  }

  /**
   * Extension point for assigning extensions services to users and groups: whether the resources
   * of the given owner may be placed on the service. All services are open to all owners for now.
   */
  private static boolean mayUse(String ownerSid,
                                SpServiceRegistration service) {
    return true;
  }
}
