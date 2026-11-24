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

package org.apache.streampipes.nats.extensions.operation.endpoint;

import org.apache.streampipes.extensions.api.runtime.SupportsEndpointResolution;
import org.apache.streampipes.extensions.management.endpoint.EndpointResolutionManagement;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerRequestEnvelope;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerTopics;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResponse;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.nats.extensions.ExtensionBrokerRequestContext;
import org.apache.streampipes.nats.extensions.operation.ExtensionBrokerResponseFactory;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndpointResolutionOperationHandlerTest {

  private static final String TOPIC_PREFIX = "sp.extensions.request";
  private static final String SERVICE_ID = "org.apache.streampipes.extensions.demo";
  private static final String APP_ID = "org.apache.streampipes.test.adapter";

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final SupportsEndpointResolution resolver =
      extractor -> List.of(ExternalEndpoint.inbound("mqtt://broker:1883", "MQTT"));
  private final EndpointResolutionOperationHandler handler = new EndpointResolutionOperationHandler(
      objectMapper,
      new EndpointResolutionManagement(Map.<String, Object>of(APP_ID, resolver)::get, appId -> null)
  );

  @Test
  void shouldResolveEndpointsFromPayload() throws Exception {
    var payload = objectMapper.writeValueAsString(new EndpointResolutionRequest(
        EndpointResolutionModelType.ADAPTER, APP_ID, new ArrayList<>(), new ArrayList<>()));

    var response = handler.handle(envelope(payload), context(List.of("endpoint-resolution")));

    assertEquals(ExtensionBrokerResponseFactory.HTTP_STATUS_OK, response.getStatusCode());
    var result = objectMapper.readValue(response.getPayload(), EndpointResolutionResponse.class);
    assertTrue(result.isSupported());
    assertEquals("mqtt://broker:1883", result.getEndpoints().get(0).getUri());
  }

  @Test
  void shouldRejectWrongTopic() throws Exception {
    var response = handler.handle(envelope("{}"), context(List.of("adapter-runtime-options")));

    assertEquals(ExtensionBrokerResponseFactory.HTTP_STATUS_BAD_REQUEST, response.getStatusCode());
  }

  @Test
  void shouldRejectMissingOrInvalidPayload() throws Exception {
    assertEquals(ExtensionBrokerResponseFactory.HTTP_STATUS_BAD_REQUEST,
        handler.handle(envelope(" "), context(List.of("endpoint-resolution"))).getStatusCode());
    assertEquals(ExtensionBrokerResponseFactory.HTTP_STATUS_BAD_REQUEST,
        handler.handle(envelope("not json"), context(List.of("endpoint-resolution"))).getStatusCode());
    assertEquals(ExtensionBrokerResponseFactory.HTTP_STATUS_BAD_REQUEST,
        handler.handle(envelope("{}"), context(List.of("endpoint-resolution"))).getStatusCode());
  }

  private ExtensionServiceBrokerRequestEnvelope envelope(String payload) {
    return new ExtensionServiceBrokerRequestEnvelope("req-1", handler.operation(), payload, null);
  }

  private ExtensionBrokerRequestContext context(List<String> segments) {
    return new ExtensionBrokerRequestContext(
        ExtensionServiceBrokerTopics.serviceTopic(TOPIC_PREFIX, SERVICE_ID, segments),
        ExtensionServiceBrokerTopics.serviceTopic(TOPIC_PREFIX, SERVICE_ID, List.of())
    );
  }
}
