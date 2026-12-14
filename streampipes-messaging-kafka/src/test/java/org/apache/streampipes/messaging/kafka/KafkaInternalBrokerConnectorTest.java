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

package org.apache.streampipes.messaging.kafka;

import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KafkaInternalBrokerConnectorTest {

  private final KafkaInternalBrokerConnector connector = new KafkaInternalBrokerConnector(
      new BrokerConnectionSettings("kafka",
          List.of(URI.create("kafka://kafka-1:9092"), URI.create("kafka://kafka-2:9093"))));

  @Test
  void usesAllEndpointsAsBootstrapServers() {
    var topic = new SimpleTopicDefinition("events");

    var protocol = connector.makeProtocol(topic, null);

    assertEquals("kafka-1:9092,kafka-2:9093", protocol.resolveBootstrapServers());
    assertSame(topic, protocol.getTopicDefinition());
    assertNull(protocol.getGroupId());
  }

  @Test
  void subscriptionIdBecomesConsumerGroup() {
    var protocol = connector.makeProtocol(new SimpleTopicDefinition("events"), "sp-pipeline-element-0");

    assertEquals("sp-pipeline-element-0", protocol.getGroupId());
  }

  @Test
  void connectionCheckFailsForUnreachableBroker() throws IOException {
    var unreachable = new KafkaInternalBrokerConnector(new BrokerConnectionSettings("kafka",
        List.of(URI.create("kafka://127.0.0.1:" + closedPort()))));

    assertTrue(unreachable.connectionCheck().isPresent());
    assertThrows(Exception.class, () -> unreachable.checkConnection(Duration.ofSeconds(2)));
  }

  private static int closedPort() throws IOException {
    try (var socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }
}
