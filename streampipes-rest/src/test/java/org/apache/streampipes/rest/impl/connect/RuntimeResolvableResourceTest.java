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

import org.apache.streampipes.connect.management.management.WorkerRestClient;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceStatus;
import org.apache.streampipes.model.runtime.RuntimeOptionsRequest;
import org.apache.streampipes.model.runtime.RuntimeOptionsResponse;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RuntimeResolvableResourceTest {

  private static final String APP_ID = "org.example.adapter";

  @Test
  void requestWithoutDeploymentConfigurationUsesAnyService() throws Exception {
    var service = new SpServiceRegistration();
    service.setSvcId("central");
    service.setStatus(SpServiceStatus.HEALTHY);
    service.setTags(Set.of(SpServiceUrlProvider.ADAPTER.getServiceTag(APP_ID)));
    var serviceDiscovery = mock(ISpServiceDiscovery.class);
    when(serviceDiscovery.findAll()).thenReturn(List.of(service));
    var resourceManager = mock(SpResourceManager.class);
    when(resourceManager.getServiceDiscovery()).thenReturn(serviceDiscovery);

    var request = new RuntimeOptionsRequest();
    request.setStaticProperties(List.of());
    request.setDeploymentConfiguration(null);
    var options = new RuntimeOptionsResponse();
    var workerRestClient = mock(WorkerRestClient.class);
    when(workerRestClient.getConfiguration(service, APP_ID, request, resourceManager)).thenReturn(options);

    var response = new RuntimeResolvableResource(workerRestClient, resourceManager)
        .fetchConfigurations(APP_ID, request);

    assertSame(options, response.getBody());
  }
}
