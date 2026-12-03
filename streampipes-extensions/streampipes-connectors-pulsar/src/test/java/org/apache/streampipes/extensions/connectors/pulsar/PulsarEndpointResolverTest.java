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

package org.apache.streampipes.extensions.connectors.pulsar;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.extensions.connectors.pulsar.adapter.PulsarProtocol;
import org.apache.streampipes.extensions.connectors.pulsar.sink.PulsarPublisherSink;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PulsarEndpointResolverTest {

  @Test
  void shouldResolveAdapterWithTopicAndSubscription() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(PulsarProtocol.PULSAR_BROKER_HOST, String.class)).thenReturn("Pulsar.plant");
    when(extractor.singleValueParameter(PulsarProtocol.PULSAR_BROKER_PORT, Integer.class)).thenReturn(6650);
    when(extractor.singleValueParameter(PulsarProtocol.PULSAR_TOPIC, String.class)).thenReturn("persistent://a/b/c");
    when(extractor.singleValueParameter(PulsarProtocol.PULSAR_SUBSCRIPTION_NAME, String.class)).thenReturn("sp");

    var endpoint = PulsarEndpointResolver.resolveAdapter(extractor).get(0);

    assertEquals("pulsar://pulsar.plant:6650", endpoint.getUri());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("persistent://a/b/c", value(endpoint, PulsarEndpointResolver.ATTR_TOPIC));
    assertEquals("sp", value(endpoint, PulsarEndpointResolver.ATTR_SUBSCRIPTION));
  }

  @Test
  void shouldResolveSinkWithItsOwnSettings() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(PulsarPublisherSink.PULSAR_HOST_KEY, String.class)).thenReturn("pulsar");
    when(extractor.singleValueParameter(PulsarPublisherSink.PULSAR_PORT_KEY, Integer.class)).thenReturn(6651);
    when(extractor.singleValueParameter(PulsarPublisherSink.TOPIC_KEY, String.class)).thenReturn("alerts");

    var endpoint = PulsarEndpointResolver.resolveSink(extractor).get(0);

    assertEquals("pulsar://pulsar:6651", endpoint.getUri());
    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals("alerts", value(endpoint, PulsarEndpointResolver.ATTR_TOPIC));
  }

  private String value(ExternalEndpoint endpoint, String key) {
    return endpoint.getAttributes().stream()
        .filter(attribute -> key.equals(attribute.getKey()))
        .map(EndpointAttribute::getValue)
        .findFirst()
        .orElse(null);
  }
}
