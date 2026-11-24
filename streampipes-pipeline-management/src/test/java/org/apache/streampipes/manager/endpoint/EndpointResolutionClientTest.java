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

package org.apache.streampipes.manager.endpoint;

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceOperationResult;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequest;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerOperations;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResponse;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndpointResolutionClientTest {

  private static final String APP_ID = "org.apache.streampipes.connect.iiot.adapters.opcua";

  private final SpServiceRegistration service = SpServiceRegistration.from(
      "ext", "group", "svc-1", "localhost", 8090, Set.of(), List.of(), "/health", Set.of()
  );

  @Test
  void shouldPostRequestAsServiceTargetAndParseResponse() throws Exception {
    var captured = new AtomicReference<ExtensionServiceRequest>();
    var body = JacksonSerializer.getObjectMapper().writeValueAsString(EndpointResolutionResponse.of(List.of(
        ExternalEndpoint.inbound("opc.tcp://plc:4840", "OPC UA").withAttribute("securityMode", "Security", "None")
    )));
    var client = client(captured, 200, body);

    var response = client.resolve(service, request());

    assertTrue(response.isSupported());
    assertEquals("opc.tcp://plc:4840", response.getEndpoints().get(0).getUri());
    assertEquals("None", response.getEndpoints().get(0).attributeValue("securityMode").orElseThrow());

    var target = captured.get().target();
    assertEquals(ExtensionServiceBrokerOperations.ENDPOINT_RESOLUTION.operationId(), target.operation());
    assertEquals("svc-1", target.serviceId());
    assertTrue(target.toPath().endsWith("/api/v1/worker/endpoints"));
    assertEquals("token", captured.get().authToken());
  }

  @Test
  void shouldSendStaticPropertiesThatTheExtensionCanDeserialize() throws Exception {
    var captured = new AtomicReference<ExtensionServiceRequest>();
    var client = client(captured, 200, "{\"supported\":true,\"endpoints\":[]}");

    client.resolve(service, request());

    var received = JacksonSerializer.getObjectMapper()
        .readValue(captured.get().payload(), EndpointResolutionRequest.class);
    assertEquals(EndpointResolutionModelType.ADAPTER, received.getModelType());
    assertEquals(APP_ID, received.getAppId());
    var property = assertInstanceOf(FreeTextStaticProperty.class, received.getStaticProperties().get(0));
    assertEquals("opc.tcp://plc:4840", property.getValue());
  }

  @Test
  void shouldTreatMissingOperationOfOlderServicesAsUnsupported() throws Exception {
    assertFalse(client(new AtomicReference<>(), 404, null).resolve(service, request()).isSupported());
    assertFalse(client(new AtomicReference<>(), 501, null).resolve(service, request()).isSupported());
  }

  @Test
  void shouldMapBadRequestToConfigurationException() throws Exception {
    var body = JacksonSerializer.getObjectMapper()
        .writeValueAsString(new SpConfigurationException("Missing server URL").toSerializable());
    var client = client(new AtomicReference<>(), 400, body);

    var exception = assertThrows(SpConfigurationException.class, () -> client.resolve(service, request()));

    assertEquals("Missing server URL", exception.getMessage());
  }

  @Test
  void shouldKeepPlainTextBodyOfBadRequest() {
    var client = client(new AtomicReference<>(), 400, "Endpoint resolution requests need a model type and an appId");

    var exception = assertThrows(SpConfigurationException.class, () -> client.resolve(service, request()));

    assertTrue(exception.getMessage().contains("model type"));
  }

  @Test
  void shouldFailOnUnexpectedStatus() {
    var client = client(new AtomicReference<>(), 500, "boom");

    assertThrows(IOException.class, () -> client.resolve(service, request()));
  }

  private EndpointResolutionClient client(AtomicReference<ExtensionServiceRequest> captured,
                                          int status,
                                          String body) {
    return new EndpointResolutionClient(
        request -> {
          captured.set(request);
          return new ExtensionServiceOperationResult(
              status,
              body == null ? null : body.getBytes(StandardCharsets.UTF_8)
          );
        },
        (target, payload) -> ExtensionServiceRequest.post(target, payload, "token")
    );
  }

  private EndpointResolutionRequest request() {
    var url = new FreeTextStaticProperty("OPC_SERVER_URL", "Server URL", "");
    url.setValue("opc.tcp://plc:4840");
    List<StaticProperty> properties = new ArrayList<>(List.of(url));
    return new EndpointResolutionRequest(EndpointResolutionModelType.ADAPTER, APP_ID, properties, new ArrayList<>());
  }
}
