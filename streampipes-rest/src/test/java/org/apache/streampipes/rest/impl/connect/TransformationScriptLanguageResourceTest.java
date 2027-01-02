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

package org.apache.streampipes.rest.impl.connect;

import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TransformationScriptLanguageResourceTest {

  private static final String APP_ID = "org.example.adapter";

  @Test
  void shouldIgnoreMissingScriptLanguageMetadataFromOlderExtensionServices() throws Exception {
    var serviceDiscovery = mock(ISpServiceDiscovery.class);
    when(serviceDiscovery.findAll()).thenReturn(List.of(adapterService()));

    var result = new TransformationScriptLanguageResource(serviceDiscovery).getAll(adapter());

    assertTrue(result.isEmpty());
  }

  @Test
  void shouldHandleAdapterWithoutDeploymentConfiguration() throws Exception {
    var serviceDiscovery = mock(ISpServiceDiscovery.class);
    when(serviceDiscovery.findAll()).thenReturn(List.of(adapterService()));
    var adapter = adapter();
    adapter.setDeploymentConfiguration(null);

    var result = new TransformationScriptLanguageResource(serviceDiscovery).getAll(adapter);

    assertTrue(result.isEmpty());
  }

  @Test
  void shouldNotUseServiceWhichDoesNotProvideTheAdapter() {
    var serviceDiscovery = mock(ISpServiceDiscovery.class);
    when(serviceDiscovery.findAll()).thenReturn(List.of(new SpServiceRegistration()));

    assertThrows(
        NoServiceEndpointsAvailableException.class,
        () -> new TransformationScriptLanguageResource(serviceDiscovery).getAll(adapter()));
  }

  private static AdapterDescription adapter() {
    var adapter = new AdapterDescription();
    adapter.setAppId(APP_ID);
    return adapter;
  }

  private static SpServiceRegistration adapterService() {
    var service = new SpServiceRegistration();
    service.setTags(Set.of(SpServiceUrlProvider.ADAPTER.getServiceTag(APP_ID)));
    return service;
  }
}
