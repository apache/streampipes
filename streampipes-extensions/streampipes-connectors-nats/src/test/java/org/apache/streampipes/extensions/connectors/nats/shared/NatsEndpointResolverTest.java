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

package org.apache.streampipes.extensions.connectors.nats.shared;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NatsEndpointResolverTest {

  @Test
  void shouldResolveOneEndpointPerServerWithSubject() {
    var extractor = extractor("nats://user:secret@Nats-1.plant.local, nats-2.plant.local:4223",
        NatsConfigUtils.USERNAME_ACCESS);

    var endpoints = NatsEndpointResolver.resolveAdapter(extractor);

    assertEquals(List.of("nats://nats-1.plant.local:4222", "nats://nats-2.plant.local:4223"),
        endpoints.stream().map(ExternalEndpoint::getUri).toList());
    var endpoint = endpoints.get(0);
    assertEquals(NatsEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("machines.>", value(endpoint, NatsEndpointResolver.ATTR_SUBJECT));
    assertEquals(EndpointAttributes.AUTH_USERNAME_PASSWORD, value(endpoint, NatsEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("false", value(endpoint, NatsEndpointResolver.ATTR_TLS));
    verify(extractor, never()).secretValue(anyString());
  }

  @Test
  void shouldResolveSinkAndReportTlsFromTheScheme() {
    var extractor = extractor("tls://nats.plant.local", NatsConfigUtils.ANONYMOUS_ACCESS);

    var endpoint = NatsEndpointResolver.resolveSink(extractor).get(0);

    assertEquals("tls://nats.plant.local:4222", endpoint.getUri());
    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals(EndpointAttributes.AUTH_ANONYMOUS, value(endpoint, NatsEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("true", value(endpoint, NatsEndpointResolver.ATTR_TLS));
  }

  @Test
  void shouldResolveNothingWithoutServers() {
    assertTrue(NatsEndpointResolver.resolveAdapter(extractor(" ", NatsConfigUtils.ANONYMOUS_ACCESS)).isEmpty());
  }

  private IStaticPropertyExtractor extractor(String urls, String accessMode) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(NatsConfigUtils.URLS_KEY, String.class)).thenReturn(urls);
    when(extractor.singleValueParameter(NatsConfigUtils.SUBJECT_KEY, String.class)).thenReturn("machines.>");
    when(extractor.selectedAlternativeInternalId(NatsConfigUtils.ACCESS_MODE)).thenReturn(accessMode);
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
