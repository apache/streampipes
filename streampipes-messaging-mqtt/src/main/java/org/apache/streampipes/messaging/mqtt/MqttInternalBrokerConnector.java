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

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.BrokerConnectionCheck;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.model.grounding.MqttTransportProtocol;
import org.apache.streampipes.model.grounding.TopicDefinition;

import com.hivemq.client.mqtt.mqtt3.Mqtt3Client;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Internal broker connector for MQTT, which connects to exactly one endpoint. The connection
 * check connects and disconnects without subscribing or publishing.
 */
class MqttInternalBrokerConnector implements InternalBrokerConnector {

  private final URI endpoint;

  MqttInternalBrokerConnector(BrokerConnectionSettings settings) {
    if (settings.endpoints().size() != 1) {
      throw new IllegalArgumentException("The MQTT internal broker needs exactly one endpoint, got "
          + settings.endpoints().size());
    }
    this.endpoint = settings.endpoints().get(0);
  }

  @Override
  public EventProducer producer(TopicDefinition topic) {
    return new MqttPublisher(makeProtocol(topic));
  }

  @Override
  public EventConsumer consumer(TopicDefinition topic, String subscriptionId) {
    return new MqttConsumer(makeProtocol(topic));
  }

  @Override
  public Optional<BrokerConnectionCheck> connectionCheck() {
    return Optional.of(this::checkConnection);
  }

  void checkConnection(Duration timeout) throws Exception {
    var timeoutMs = Math.max(1, timeout.toMillis());
    var client = Mqtt3Client.builder()
        .identifier("sp-connection-check-" + UUID.randomUUID())
        .serverHost(endpoint.getHost())
        .serverPort(endpoint.getPort())
        .transportConfig()
        .socketConnectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .mqttConnectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .applyTransportConfig()
        .buildAsync();
    var connect = client.connectWith().cleanSession(true).send();
    try {
      connect.get(2 * timeoutMs, TimeUnit.MILLISECONDS);
    } finally {
      // Also after a timeout: a late connection must not stay open.
      connect.whenComplete((ack, error) -> {
        if (error == null) {
          client.disconnect();
        }
      });
    }
  }

  MqttTransportProtocol makeProtocol(TopicDefinition topic) {
    var protocol = new MqttTransportProtocol();
    protocol.setBrokerHostname(endpoint.getHost());
    protocol.setPort(endpoint.getPort());
    protocol.setTopicDefinition(topic);
    return protocol;
  }
}
