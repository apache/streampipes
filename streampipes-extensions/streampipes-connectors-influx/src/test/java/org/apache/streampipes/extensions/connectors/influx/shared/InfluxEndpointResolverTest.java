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

package org.apache.streampipes.extensions.connectors.influx.shared;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InfluxEndpointResolverTest {

  @Test
  void shouldResolveSinkWithDatabaseMeasurementAndTokenWithoutReadingIt() {
    var extractor = extractor("https", "Influx.plant", 8087, InfluxKeys.DATABASE_TOKEN_ALT);

    var endpoint = InfluxEndpointResolver.resolveSink(extractor).get(0);

    assertEquals("https://influx.plant:8087", endpoint.getUri());
    assertEquals(InfluxEndpointResolver.PROTOCOL, endpoint.getProtocol());
    assertEquals(EndpointDirection.OUTBOUND, endpoint.getDirection());
    assertEquals("plant", value(endpoint, InfluxEndpointResolver.ATTR_DATABASE));
    assertEquals("energy", value(endpoint, InfluxEndpointResolver.ATTR_MEASUREMENT));
    assertEquals(EndpointAttributes.AUTH_TOKEN, value(endpoint, InfluxEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("true", value(endpoint, InfluxEndpointResolver.ATTR_TLS));
    verify(extractor, never()).secretValue(anyString());
  }

  @Test
  void shouldResolveAdapterWithDefaultsAndUsernamePassword() {
    var extractor = extractor(null, "influx", null, InfluxKeys.USERNAME_PASSWORD_ALT);

    var endpoint = InfluxEndpointResolver.resolveAdapter(extractor).get(0);

    assertEquals("http://influx:8086", endpoint.getUri());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals(EndpointAttributes.AUTH_USERNAME_PASSWORD,
        value(endpoint, InfluxEndpointResolver.ATTR_AUTHENTICATION));
    assertEquals("false", value(endpoint, InfluxEndpointResolver.ATTR_TLS));
  }

  private IStaticPropertyExtractor extractor(String protocol, String host, Integer port, String authentication) {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.selectedSingleValueInternalName(InfluxKeys.DATABASE_PROTOCOL, String.class)).thenReturn(protocol);
    when(extractor.singleValueParameter(InfluxKeys.DATABASE_HOST_KEY, String.class)).thenReturn(host);
    when(extractor.singleValueParameter(InfluxKeys.DATABASE_PORT_KEY, Integer.class)).thenReturn(port);
    when(extractor.singleValueParameter(InfluxKeys.DATABASE_NAME_KEY, String.class)).thenReturn("plant");
    when(extractor.singleValueParameter(InfluxKeys.DATABASE_MEASUREMENT_KEY, String.class)).thenReturn("energy");
    when(extractor.selectedAlternativeInternalId(InfluxKeys.DATABASE_AUTHENTICATION)).thenReturn(authentication);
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
