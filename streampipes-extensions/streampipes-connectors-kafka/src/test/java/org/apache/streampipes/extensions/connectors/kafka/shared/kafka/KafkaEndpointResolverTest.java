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

package org.apache.streampipes.extensions.connectors.kafka.shared.kafka;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KafkaEndpointResolverTest {

  @Test
  void shouldResolveOneInboundEndpointPerBrokerWithTopic() {
    var extractor = extractor(" Broker1:9092 , broker2:9093, broker1:9092", KafkaConfigProvider.UNAUTHENTICATED_PLAIN);
    when(extractor.selectedSingleValue(KafkaConfigProvider.TOPIC_KEY, String.class)).thenReturn("machine-data");

    var endpoints = KafkaEndpointResolver.resolveAdapter(extractor);

    assertEquals(List.of("kafka://broker1:9092", "kafka://broker2:9093"),
        endpoints.stream().map(ExternalEndpoint::getUri).toList());
    var endpoint = endpoints.get(0);
    assertEquals(KafkaEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("machine-data", value(endpoint, KafkaEndpointResolver.ATTR_TOPIC));
    assertEquals(EndpointAttributes.AUTH_ANONYMOUS, value(endpoint, KafkaEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("false", value(endpoint, KafkaEndpointResolver.ATTR_TLS));
    assertNull(value(endpoint, KafkaEndpointResolver.ATTR_SASL_MECHANISM));
  }

  @Test
  void shouldReportSaslAndTlsOfTheSinkWithoutReadingThePassword() {
    var extractor = extractor("broker:9093", KafkaConfigProvider.SASL_SSL);
    when(extractor.singleValueParameter(KafkaConfigProvider.TOPIC_KEY, String.class)).thenReturn("alerts");
    when(extractor.selectedSingleValue(KafkaConfigProvider.SECURITY_MECHANISM, String.class))
        .thenReturn("SCRAM-SHA-512");

    var endpoint = KafkaEndpointResolver.resolveSink(extractor).get(0);

    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals("alerts", value(endpoint, KafkaEndpointResolver.ATTR_TOPIC));
    assertEquals(EndpointAttributes.AUTH_USERNAME_PASSWORD,
        value(endpoint, KafkaEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("SCRAM-SHA-512", value(endpoint, KafkaEndpointResolver.ATTR_SASL_MECHANISM));
    assertEquals("true", value(endpoint, KafkaEndpointResolver.ATTR_TLS));
    verify(extractor, never()).secretValue(anyString());
  }

  @Test
  void shouldLetTheSecurityProtocolOfAdditionalPropertiesWin() {
    var extractor = extractor("broker:9092", KafkaConfigProvider.UNAUTHENTICATED_PLAIN);
    when(extractor.codeblockValue(KafkaConfigProvider.ADDITIONAL_PROPERTIES))
        .thenReturn("# override\nsecurity.protocol = ssl\nlinger.ms=5");

    var endpoint = KafkaEndpointResolver.resolveAdapter(extractor).get(0);

    assertEquals("true", value(endpoint, KafkaEndpointResolver.ATTR_TLS));
    verify(extractor, never()).selectedSingleValue(KafkaConfigProvider.SECURITY_MECHANISM, String.class);
  }

  @Test
  void shouldFailForAnInvalidBrokerListLikeTheConnection() {
    var extractor = extractor("not a broker", KafkaConfigProvider.UNAUTHENTICATED_PLAIN);

    assertThrows(SpRuntimeException.class, () -> KafkaEndpointResolver.resolveAdapter(extractor));
  }

  private IStaticPropertyExtractor extractor(String bootstrapServers, String accessMode) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(KafkaConfigProvider.BOOTSTRAP_SERVERS_KEY, String.class))
        .thenReturn(bootstrapServers);
    when(extractor.selectedAlternativeInternalId(KafkaConfigProvider.ACCESS_MODE)).thenReturn(accessMode);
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
