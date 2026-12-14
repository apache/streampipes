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

package org.apache.streampipes.extensions.connectors.mqtt.shared;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MqttEndpointResolverTest {

  @Test
  void shouldResolveAdapterAsInboundEndpointWithTopic() {
    var extractor = extractor("tcp://broker.plant.local:1883", "sensors/vibration/#",
        MqttConnectUtils.USERNAME_ACCESS);

    var endpoints = MqttEndpointResolver.resolveAdapter(extractor);

    assertEquals(1, endpoints.size());
    var endpoint = endpoints.get(0);
    assertEquals("tcp://broker.plant.local:1883", endpoint.getUri());
    assertEquals(MqttEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("sensors/vibration/#", value(endpoint, MqttEndpointResolver.ATTR_TOPIC));
    assertEquals(EndpointAttributes.AUTH_USERNAME_PASSWORD, value(endpoint, MqttEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("false", value(endpoint, MqttEndpointResolver.ATTR_TLS));
    assertNull(value(endpoint, MqttEndpointResolver.ATTR_QOS));
    verify(extractor, never()).secretValue(anyString());
  }

  @Test
  void shouldResolveSinkAsOutboundEndpointWithQos() {
    var extractor = extractor("mqtts://broker.plant.local", "alerts/vibration",
        MqttConnectUtils.ANONYMOUS_ACCESS);
    when(extractor.selectedSingleValue(MqttConnectUtils.QOS_LEVEL_KEY, String.class))
        .thenReturn("1 - at-least-once");

    var endpoint = MqttEndpointResolver.resolveSink(extractor).get(0);

    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals("1", value(endpoint, MqttEndpointResolver.ATTR_QOS));
    assertEquals(EndpointAttributes.AUTH_ANONYMOUS, value(endpoint, MqttEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("true", value(endpoint, MqttEndpointResolver.ATTR_TLS));
  }

  @Test
  void shouldBuildBrokerUriWithDefaultPortAndWithoutCredentials() {
    var extractor = extractor("tcp://plant:secret@Broker.Plant.local", "t", MqttConnectUtils.USERNAME_ACCESS);

    assertEquals("tcp://broker.plant.local:1883", MqttEndpointResolver.resolveAdapter(extractor).get(0).getUri());
    assertEquals("ssl://broker:8883", MqttEndpointResolver.brokerUrl(extractor("ssl://broker", "t",
        MqttConnectUtils.ANONYMOUS_ACCESS)));
    assertEquals("tcp://broker:1884", MqttEndpointResolver.brokerUrl(extractor("broker:1884", "t",
        MqttConnectUtils.ANONYMOUS_ACCESS)));
  }

  @Test
  void shouldReportTlsForClientCertificateAccess() {
    var extractor = extractor("tcp://broker:1883", "t", MqttConnectUtils.CLIENT_CERT_ACCESS);

    var endpoint = MqttEndpointResolver.resolveAdapter(extractor).get(0);

    assertEquals(EndpointAttributes.AUTH_CERTIFICATE, value(endpoint, MqttEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("true", value(endpoint, MqttEndpointResolver.ATTR_TLS));
  }

  private IStaticPropertyExtractor extractor(String brokerUrl, String topic, String accessMode) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(MqttConnectUtils.BROKER_URL, String.class)).thenReturn(brokerUrl);
    when(extractor.singleValueParameter(MqttConnectUtils.TOPIC, String.class)).thenReturn(topic);
    when(extractor.selectedAlternativeInternalId(MqttConnectUtils.ACCESS_MODE)).thenReturn(accessMode);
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
