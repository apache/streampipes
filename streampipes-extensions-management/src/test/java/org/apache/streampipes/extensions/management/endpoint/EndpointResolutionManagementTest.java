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

package org.apache.streampipes.extensions.management.endpoint;

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.extensions.api.runtime.SupportsEndpointResolution;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.helpers.Labels;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndpointResolutionManagementTest {

  private static final String ADAPTER_APP_ID = "org.apache.streampipes.test.adapter";
  private static final String SINK_APP_ID = "org.apache.streampipes.test.sink";

  private final SupportsEndpointResolution urlResolver = extractor -> List.of(
      ExternalEndpoint.inbound(extractor.singleValueParameter("url", String.class), "TEST")
  );

  @Test
  void shouldResolveEndpointsOfAdapter() throws SpConfigurationException {
    var management = management(Map.of(ADAPTER_APP_ID, urlResolver), Map.of());

    var response = management.resolve(request(EndpointResolutionModelType.ADAPTER, ADAPTER_APP_ID,
        List.of(textProperty("url", "opc.tcp://plc:4840"))));

    assertTrue(response.isSupported());
    assertEquals(1, response.getEndpoints().size());
    assertEquals("opc.tcp://plc:4840", response.getEndpoints().get(0).getUri());
    assertEquals(EndpointDirection.INBOUND, response.getEndpoints().get(0).getDirection());
  }

  @Test
  void shouldLookUpDataSinksSeparatelyFromAdapters() throws SpConfigurationException {
    SupportsEndpointResolution sinkResolver = extractor -> List.of(ExternalEndpoint.outbound("mqtt://broker", "MQTT"));
    var management = management(Map.of(ADAPTER_APP_ID, urlResolver), Map.of(SINK_APP_ID, sinkResolver));

    var sinkResponse = management.resolve(request(EndpointResolutionModelType.DATA_SINK, SINK_APP_ID, List.of()));
    var wrongTypeResponse = management.resolve(
        request(EndpointResolutionModelType.DATA_SINK, ADAPTER_APP_ID, List.of()));

    assertTrue(sinkResponse.isSupported());
    assertEquals(EndpointDirection.OUTBOUND, sinkResponse.getEndpoints().get(0).getDirection());
    assertFalse(wrongTypeResponse.isSupported());
  }

  @Test
  void shouldReportUnsupportedForUnknownAppId() throws SpConfigurationException {
    var management = management(Map.of(), Map.of());

    var response = management.resolve(request(EndpointResolutionModelType.ADAPTER, "unknown", List.of()));

    assertFalse(response.isSupported());
    assertTrue(response.getEndpoints().isEmpty());
  }

  @Test
  void shouldReportUnsupportedForDeclarerWithoutResolver() throws SpConfigurationException {
    var management = management(Map.of(ADAPTER_APP_ID, new Object()), Map.of());

    var response = management.resolve(request(EndpointResolutionModelType.ADAPTER, ADAPTER_APP_ID, List.of()));

    assertFalse(response.isSupported());
  }

  @Test
  void shouldRejectRequestsWithoutModelTypeOrAppId() {
    var management = management(Map.of(), Map.of());

    assertThrows(IllegalArgumentException.class,
        () -> management.resolve(request(null, ADAPTER_APP_ID, List.of())));
    assertThrows(IllegalArgumentException.class,
        () -> management.resolve(request(EndpointResolutionModelType.ADAPTER, " ", List.of())));
    assertThrows(IllegalArgumentException.class, () -> management.resolve(null));
  }

  @Test
  void shouldRefuseAccessToSecretValues() {
    SupportsEndpointResolution secretReader = extractor -> {
      extractor.secretValue("password");
      return List.of();
    };
    var management = management(Map.of(ADAPTER_APP_ID, secretReader), Map.of());
    var secret = StaticProperties.secretValue(Labels.withId("password"));
    secret.setValue("do-not-leak");

    var exception = assertThrows(SpConfigurationException.class, () -> management.resolve(
        request(EndpointResolutionModelType.ADAPTER, ADAPTER_APP_ID, List.of(secret))));

    assertInstanceOf(SecretRejectingStaticPropertyExtractor.SecretAccessNotAllowedException.class,
        exception.getCause());
    assertFalse(exception.getMessage().contains("do-not-leak"));
  }

  @Test
  void shouldWrapRuntimeExceptionsOfIncompleteConfigurations() {
    var management = management(Map.of(ADAPTER_APP_ID, urlResolver), Map.of());

    assertThrows(SpConfigurationException.class, () -> management.resolve(
        request(EndpointResolutionModelType.ADAPTER, ADAPTER_APP_ID, List.of())));
  }

  @Test
  void shouldTreatNullResultAsNoEndpoints() throws SpConfigurationException {
    SupportsEndpointResolution nullResolver = extractor -> null;
    var management = management(Map.of(ADAPTER_APP_ID, nullResolver), Map.of());

    var response = management.resolve(request(EndpointResolutionModelType.ADAPTER, ADAPTER_APP_ID, List.of()));

    assertTrue(response.isSupported());
    assertTrue(response.getEndpoints().isEmpty());
  }

  private EndpointResolutionManagement management(Map<String, Object> adapters, Map<String, Object> sinks) {
    return new EndpointResolutionManagement(adapters::get, sinks::get);
  }

  private EndpointResolutionRequest request(EndpointResolutionModelType type,
                                            String appId,
                                            List<StaticProperty> staticProperties) {
    return new EndpointResolutionRequest(type, appId, new ArrayList<>(staticProperties), new ArrayList<>());
  }

  private FreeTextStaticProperty textProperty(String internalName, String value) {
    var property = StaticProperties.stringFreeTextProperty(Labels.withId(internalName));
    property.setValue(value);
    return property;
  }
}
