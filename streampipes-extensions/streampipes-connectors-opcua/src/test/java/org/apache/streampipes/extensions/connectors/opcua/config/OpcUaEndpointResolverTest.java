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

package org.apache.streampipes.extensions.connectors.opcua.config;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.eclipse.milo.opcua.stack.core.security.SecurityPolicy;
import org.eclipse.milo.opcua.stack.core.types.enumerated.MessageSecurityMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.ADAPTER_TYPE;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.AVAILABLE_NODES;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.OPC_HOST;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.OPC_HOST_OR_URL;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.OPC_SERVER_HOST;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.OPC_SERVER_PORT;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.OPC_SERVER_URL;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.OPC_URL;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.PULLING_INTERVAL;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.PULL_MODE;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.SUBSCRIPTION_MODE;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.USERNAME_GROUP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpcUaEndpointResolverTest {

  @Test
  void shouldBuildServerUrlFromUrlAlternativeAndAddPrefix() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.selectedAlternativeInternalId(OPC_HOST_OR_URL.name())).thenReturn(OPC_URL.name());
    when(extractor.singleValueParameter(OPC_SERVER_URL.name(), String.class)).thenReturn("10.0.4.12:4840/milo");

    assertEquals("opc.tcp://10.0.4.12:4840/milo", SpOpcUaConfigExtractor.extractServerUrl(extractor));
  }

  @Test
  void shouldBuildServerUrlFromHostAndPortAlternative() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.selectedAlternativeInternalId(OPC_HOST_OR_URL.name())).thenReturn(OPC_HOST.name());
    when(extractor.singleValueParameter(OPC_SERVER_HOST.name(), String.class)).thenReturn("opc.tcp://plc-01");
    when(extractor.singleValueParameter(OPC_SERVER_PORT.name(), int.class)).thenReturn(4840);

    assertEquals("opc.tcp://plc-01:4840", SpOpcUaConfigExtractor.extractServerUrl(extractor));
  }

  @Test
  void shouldAddDefaultPortToServerUri() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.selectedAlternativeInternalId(OPC_HOST_OR_URL.name())).thenReturn(OPC_URL.name());
    when(extractor.singleValueParameter(OPC_SERVER_URL.name(), String.class)).thenReturn("PLC-01/milo/");

    assertEquals("opc.tcp://plc-01:4840/milo", OpcUaEndpointResolver.serverUri(extractor));
  }

  @Test
  void shouldResolvePullAdapterWithoutTouchingSecrets() {
    var extractor = connectionExtractor(USERNAME_GROUP.name());
    when(extractor.selectedAlternativeInternalId(ADAPTER_TYPE.name())).thenReturn(PULL_MODE.name());
    when(extractor.singleValueParameter(PULLING_INTERVAL.name(), Integer.class)).thenReturn(1000);
    when(extractor.selectedTreeNodesInternalNames(AVAILABLE_NODES.name(), String.class))
        .thenReturn(List.of("ns=3;s=Oven.Zone1.Temp", "ns=3;s=Oven.Zone2.Temp"));

    var endpoints = OpcUaEndpointResolver.resolveAdapter(extractor);

    assertEquals(1, endpoints.size());
    var endpoint = endpoints.get(0);
    assertEquals("opc.tcp://10.0.4.12:4840", endpoint.getUri());
    assertEquals(OpcUaEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("SignAndEncrypt", value(endpoint, OpcUaEndpointResolver.ATTR_SECURITY_MODE));
    assertEquals("Basic256Sha256", value(endpoint, OpcUaEndpointResolver.ATTR_SECURITY_POLICY));
    assertEquals(EndpointAttributes.AUTH_USERNAME_PASSWORD, value(endpoint, OpcUaEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("2", value(endpoint, OpcUaEndpointResolver.ATTR_NODE_COUNT));
    assertEquals(OpcUaEndpointResolver.READ_MODE_PULL, value(endpoint, OpcUaEndpointResolver.ATTR_READ_MODE));
    assertEquals("1000", value(endpoint, OpcUaEndpointResolver.ATTR_PULL_INTERVAL));
    verify(extractor, never()).secretValue(anyString());
  }

  @Test
  void shouldResolveSubscriptionAdapterWithoutPullInterval() {
    var extractor = connectionExtractor(SharedUserConfiguration.USER_AUTHENTICATION_ANONYMOUS);
    when(extractor.selectedAlternativeInternalId(ADAPTER_TYPE.name())).thenReturn(SUBSCRIPTION_MODE.name());
    when(extractor.selectedTreeNodesInternalNames(AVAILABLE_NODES.name(), String.class)).thenReturn(List.of());

    var endpoint = OpcUaEndpointResolver.resolveAdapter(extractor).get(0);

    assertEquals(OpcUaEndpointResolver.READ_MODE_SUBSCRIPTION, value(endpoint, OpcUaEndpointResolver.ATTR_READ_MODE));
    assertEquals(EndpointAttributes.AUTH_ANONYMOUS, value(endpoint, OpcUaEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("0", value(endpoint, OpcUaEndpointResolver.ATTR_NODE_COUNT));
    assertNull(value(endpoint, OpcUaEndpointResolver.ATTR_PULL_INTERVAL));
  }

  @Test
  void shouldResolveSinkAsOutboundWithTargetNode() {
    var extractor = connectionExtractor(SharedUserConfiguration.X509_GROUP);
    when(extractor.selectedTreeNodesInternalNames(AVAILABLE_NODES.name(), String.class))
        .thenReturn(List.of("ns=2;s=Line1.Setpoint"));

    var endpoint = OpcUaEndpointResolver.resolveSink(extractor).get(0);

    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals("ns=2;s=Line1.Setpoint", value(endpoint, OpcUaEndpointResolver.ATTR_TARGET_NODE));
    assertEquals(EndpointAttributes.AUTH_CERTIFICATE, value(endpoint, OpcUaEndpointResolver.ATTR_AUTHENTICATION));
  }

  @Test
  void shouldResolveAlarmAdapterWithConnectionAttributesOnly() {
    var extractor = connectionExtractor(SharedUserConfiguration.USER_AUTHENTICATION_ANONYMOUS);

    var endpoint = OpcUaEndpointResolver.resolveAlarmAdapter(extractor).get(0);

    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals(3, endpoint.getAttributes().size());
  }

  private IStaticPropertyExtractor connectionExtractor(String authenticationAlternative) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.selectedAlternativeInternalId(OPC_HOST_OR_URL.name())).thenReturn(OPC_URL.name());
    when(extractor.singleValueParameter(OPC_SERVER_URL.name(), String.class)).thenReturn("opc.tcp://10.0.4.12:4840");
    when(extractor.selectedSingleValueInternalName(SharedUserConfiguration.SECURITY_MODE, String.class))
        .thenReturn(MessageSecurityMode.SignAndEncrypt.name());
    when(extractor.selectedSingleValue(SharedUserConfiguration.SECURITY_POLICY, String.class))
        .thenReturn(SecurityPolicy.Basic256Sha256.name());
    when(extractor.selectedAlternativeInternalId(SharedUserConfiguration.USER_AUTHENTICATION))
        .thenReturn(authenticationAlternative);
    return extractor;
  }

  private String value(ExternalEndpoint endpoint, String key) {
    return endpoint.getAttributes().stream()
        .filter(attribute -> key.equals(attribute.getKey()))
        .map(EndpointAttribute::getValue)
        .findFirst()
        .orElse(null);
  }
}
