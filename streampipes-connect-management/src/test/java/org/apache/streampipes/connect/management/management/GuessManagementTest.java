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

package org.apache.streampipes.connect.management.management;

import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.manager.api.extensions.IExtensionsServiceEndpointGenerator;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GuessManagementTest {

  private static final String APP_ID = "org.example.adapter";

  @Test
  void adapterWithoutDeploymentConfigurationIsSampledOnAnyService() throws Exception {
    var endpointGenerator = mock(IExtensionsServiceEndpointGenerator.class);
    when(endpointGenerator.selectService(APP_ID, SpServiceUrlProvider.ADAPTER, Set.of()))
        .thenThrow(new NoServiceEndpointsAvailableException("no service"));
    var adapter = new AdapterDescription();
    adapter.setAppId(APP_ID);
    adapter.setDeploymentConfiguration(null);

    // The service lookup is reached with no desired tags instead of failing on the configuration
    assertThrows(
        NoServiceEndpointsAvailableException.class,
        () -> new GuessManagement(endpointGenerator, null, null).getSampleData(adapter));
  }
}
