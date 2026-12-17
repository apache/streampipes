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

import org.apache.streampipes.loadbalance.unit.ExtensionsServiceEndpointUtils;
import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.deployment.ExtensionDeploymentConfiguration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What an adapter or pipeline element needs from the extensions service it runs on.
 *
 * @param elementTag  the tag a service carries when it provides the element (e.g. DATA_SINK:appId)
 * @param desiredTags the service tags the user restricted the element to, empty for "any service"
 * @param ownerSid    the owner of the resource the element belongs to, {@code null} if unknown.
 *                    Only pipeline elements which already carry their owner provide it today;
 *                    adapters and requests built from an app id do not. Every path has to resolve
 *                    the owner before {@link ExtensionPlacement} restricts services per owner.
 */
public record PlacementRequest(SpServiceTag elementTag,
                               Set<SpServiceTag> desiredTags,
                               String ownerSid) {

  public PlacementRequest {
    desiredTags = desiredTags == null
        ? Set.of()
        : desiredTags.stream().filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
  }

  public static PlacementRequest of(String appId,
                                    SpServiceUrlProvider type,
                                    Set<SpServiceTag> desiredTags) {
    return new PlacementRequest(type.getServiceTag(appId), desiredTags, null);
  }

  public static PlacementRequest forPipelineElement(InvocableStreamPipesEntity element) {
    return new PlacementRequest(
        ExtensionsServiceEndpointUtils.getPipelineElementType(element).getServiceTag(element.getAppId()),
        desiredTags(element.getDeploymentConfiguration()),
        element.getCorrespondingUser()
    );
  }

  public static PlacementRequest forAdapter(AdapterDescription adapter) {
    return of(adapter.getAppId(), SpServiceUrlProvider.ADAPTER, desiredTags(adapter.getDeploymentConfiguration()));
  }

  /**
   * The service tags of a deployment configuration; a missing configuration means "any service".
   */
  public static Set<SpServiceTag> desiredTags(ExtensionDeploymentConfiguration configuration) {
    if (configuration == null || configuration.getDesiredServiceTags() == null) {
      return Set.of();
    }
    return configuration.getDesiredServiceTags();
  }

  /**
   * A message for the case that no service fulfils this request.
   */
  public String noServiceMessage() {
    var invalidTags = ExtensionPlacement.invalidTags(this);
    if (!invalidTags.isEmpty()) {
      return "'%s' is restricted to service tags that cannot be used for placement: %s"
          .formatted(elementTag.getValue(), format(invalidTags));
    }
    if (desiredTags.isEmpty()) {
      return "No active extensions service provides '%s' - are all software components running?"
          .formatted(elementTag.getValue());
    }
    return "No active extensions service with the service tags %s provides '%s'"
        .formatted(format(desiredTags), elementTag.getValue());
  }

  private static String format(Set<SpServiceTag> tags) {
    return tags.stream()
        .map(tag -> String.valueOf(tag.getValue()))
        .sorted()
        .collect(Collectors.joining(", ", "[", "]"));
  }
}
