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

package org.apache.streampipes.svcdiscovery;

import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerTopics;
import org.apache.streampipes.storage.api.system.IExtensionsServiceStorage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SpServiceDiscoveryCoreTest {

  private static final SpServiceTag EDGE = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "edge");
  private static final SpServiceTag HTTP =
      SpServiceTag.create(SpServiceTagPrefix.CUSTOM, ExtensionServiceBrokerTopics.TRANSPORT_TAG_HTTP);
  private static final SpServiceTag NATS =
      SpServiceTag.create(SpServiceTagPrefix.CUSTOM, ExtensionServiceBrokerTopics.TRANSPORT_TAG_NATS);
  private static final SpServiceTag PROCESSOR =
      SpServiceTag.create(SpServiceTagPrefix.DATA_PROCESSOR, "some.processor");

  @Test
  void customServiceTagsContainOnlyTagsConfiguredByUsers() {
    var discovery = discoveryWithServiceTags(Set.of(EDGE, HTTP, NATS, PROCESSOR));

    assertEquals(Set.of(EDGE), discovery.getCustomServiceTags(true));
  }

  @Test
  void serviceWithoutConfiguredTagsOffersNoCustomServiceTags() {
    var discovery = discoveryWithServiceTags(Set.of(HTTP, NATS, PROCESSOR));

    assertEquals(Set.of(), discovery.getCustomServiceTags(true));
  }

  @Test
  void transportTagsRemainOnTheRegistration() {
    var discovery = discoveryWithServiceTags(Set.of(EDGE, NATS));

    var services = discovery.getService(true);

    assertEquals(Set.of(EDGE, NATS), services.get(0).getTags());
  }

  private SpServiceDiscoveryCore discoveryWithServiceTags(Set<SpServiceTag> tags) {
    var registration = new SpServiceRegistration();
    registration.setTags(tags);
    var storage = mock(IExtensionsServiceStorage.class);
    when(storage.findAll()).thenReturn(List.of(registration));
    return new SpServiceDiscoveryCore(storage);
  }
}
