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

package org.apache.streampipes.messaging.nats;

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.commons.environment.variable.StringEnvironmentVariable;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NatsInternalBrokerConnectorTest {

  private static final BrokerConnectionSettings SETTINGS = new BrokerConnectionSettings("nats",
      List.of(URI.create("nats://nats-1:4222"), URI.create("nats://nats-2:4223")));

  @Test
  void usesAllEndpointsAndTopicAsSubject() {
    var connector = new NatsInternalBrokerConnector(SETTINGS, environment(null));

    var config = connector.makeConfig(new SimpleTopicDefinition("org.apache.streampipes.events"));

    assertEquals("nats://nats-1:4222,nats://nats-2:4223", config.getNatsUrls());
    assertEquals("org.apache.streampipes.events", config.getSubject());
    assertNull(config.getUsername());
  }

  @Test
  void readsTokenFromLocalEnvironment() {
    assertEquals("secret", new NatsInternalBrokerConnector(SETTINGS, environment("secret")).token());
    assertNull(new NatsInternalBrokerConnector(SETTINGS, environment(" ")).token());
  }

  @Test
  void createsNatsProducersAndConsumers() {
    var connector = new NatsInternalBrokerConnector(SETTINGS, environment(null));
    var topic = new SimpleTopicDefinition("events");

    assertInstanceOf(NatsPublisher.class, connector.producer(topic));
    assertInstanceOf(NatsConsumer.class, connector.consumer(topic, "ignored"));
  }

  private static Environment environment(String token) {
    var tokenVariable = mock(StringEnvironmentVariable.class);
    when(tokenVariable.getValueOrDefault()).thenReturn(token);
    var environment = mock(Environment.class);
    when(environment.getNatsToken()).thenReturn(tokenVariable);
    return environment;
  }

  @Test
  void connectionCheckFailsForUnreachableBroker() throws IOException {
    var settings = new BrokerConnectionSettings("nats", List.of(URI.create("nats://127.0.0.1:" + closedPort())));
    var connector = new NatsInternalBrokerConnector(settings, environment(null));

    assertTrue(connector.connectionCheck().isPresent());
    assertThrows(IOException.class, () -> connector.checkConnection(Duration.ofSeconds(2)));
  }

  private static int closedPort() throws IOException {
    try (var socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }
}
