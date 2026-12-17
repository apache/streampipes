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
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceStatus;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExtensionsServiceEndpointGeneratorTest {

  private static final String APP_ID = "org.example.adapter";
  private static final SpServiceTag EDGE = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "edge");

  private final SpServiceRegistration central = service("central");
  private final SpServiceRegistration edge = service("edge", EDGE);
  private final ISpServiceDiscovery serviceDiscovery = mock(ISpServiceDiscovery.class);
  private final ExtensionsServiceEndpointGenerator generator =
      new ExtensionsServiceEndpointGenerator(serviceDiscovery);

  @Test
  void selectsFirstProviderWithoutServiceTags() throws NoServiceEndpointsAvailableException {
    when(serviceDiscovery.findAll()).thenReturn(List.of(central, edge));

    assertSame(central, generator.selectService(APP_ID, SpServiceUrlProvider.ADAPTER, Set.of()));
  }

  @Test
  void selectsOnlyServicesWithTheDesiredTags() throws NoServiceEndpointsAvailableException {
    when(serviceDiscovery.findAll()).thenReturn(List.of(central, edge));

    assertSame(edge, generator.selectService(APP_ID, SpServiceUrlProvider.ADAPTER, Set.of(EDGE)));
  }

  @Test
  void failsInsteadOfFallingBackWhenNoTaggedServiceIsHealthy() {
    edge.setStatus(SpServiceStatus.UNHEALTHY);
    when(serviceDiscovery.findAll()).thenReturn(List.of(central, edge));

    var exception = assertThrows(
        NoServiceEndpointsAvailableException.class,
        () -> generator.selectService(APP_ID, SpServiceUrlProvider.ADAPTER, Set.of(EDGE)));

    assertEquals(
        "No active extensions service with the service tags [edge] provides 'org.example.adapter'",
        exception.getMessage());
  }

  private static SpServiceRegistration service(String id, SpServiceTag... customTags) {
    var service = new SpServiceRegistration();
    service.setSvcId(id);
    service.setStatus(SpServiceStatus.HEALTHY);
    var tags = new HashSet<>(Arrays.asList(customTags));
    tags.add(SpServiceUrlProvider.ADAPTER.getServiceTag(APP_ID));
    service.setTags(tags);
    return service;
  }
}
