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

package org.apache.streampipes.messaging.mqtt;

import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MqttInternalBrokerConnectorTest {

  @Test
  void usesTheSingleEndpoint() {
    var connector = new MqttInternalBrokerConnector(
        new BrokerConnectionSettings("mqtt", List.of(URI.create("tcp://mosquitto:1883"))));

    var protocol = connector.makeProtocol(new SimpleTopicDefinition("events"));

    assertEquals("mosquitto", protocol.getBrokerHostname());
    assertEquals(1883, protocol.getPort());
    assertEquals("events", protocol.getTopicDefinition().getActualTopicName());
  }

  @Test
  void rejectsSeveralEndpoints() {
    var settings = new BrokerConnectionSettings("mqtt",
        List.of(URI.create("tcp://mqtt-1:1883"), URI.create("tcp://mqtt-2:1883")));

    assertThrows(IllegalArgumentException.class, () -> new MqttInternalBrokerConnector(settings));
  }

  @Test
  void connectionCheckFailsForUnreachableBroker() throws IOException {
    var connector = new MqttInternalBrokerConnector(new BrokerConnectionSettings("mqtt",
        List.of(URI.create("tcp://127.0.0.1:" + closedPort()))));

    assertTrue(connector.connectionCheck().isPresent());
    assertThrows(Exception.class, () -> connector.checkConnection(Duration.ofSeconds(2)));
  }

  private static int closedPort() throws IOException {
    try (var socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }
}
