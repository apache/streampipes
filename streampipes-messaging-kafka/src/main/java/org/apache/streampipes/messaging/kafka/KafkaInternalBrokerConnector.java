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

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.BrokerConnectionCheck;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.model.grounding.KafkaTransportProtocol;
import org.apache.streampipes.model.grounding.TopicDefinition;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.DescribeClusterOptions;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Internal broker connector for Kafka. All endpoints are used as bootstrap servers; the
 * subscription id becomes the consumer group. The connection check discovers the cluster
 * metadata.
 */
class KafkaInternalBrokerConnector implements InternalBrokerConnector {

  private final URI firstEndpoint;
  private final String bootstrapServers;

  KafkaInternalBrokerConnector(BrokerConnectionSettings settings) {
    this.firstEndpoint = settings.endpoints().get(0);
    this.bootstrapServers = settings.endpoints().stream()
        .map(endpoint -> endpoint.getHost() + ":" + endpoint.getPort())
        .collect(Collectors.joining(","));
  }

  @Override
  public EventProducer producer(TopicDefinition topic) {
    return new SpKafkaProducer(makeProtocol(topic, null));
  }

  @Override
  public EventConsumer consumer(TopicDefinition topic, String subscriptionId) {
    return new SpKafkaConsumer(makeProtocol(topic, subscriptionId));
  }

  @Override
  public Optional<BrokerConnectionCheck> connectionCheck() {
    return Optional.of(this::checkConnection);
  }

  void checkConnection(Duration timeout) throws Exception {
    var timeoutMs = (int) Math.min(Integer.MAX_VALUE, Math.max(1, timeout.toMillis()));
    var props = new Properties();
    props.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
    props.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, timeoutMs);
    props.put(AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, timeoutMs);
    // Few connection attempts per check: each failed attempt logs a warning.
    props.put(AdminClientConfig.RECONNECT_BACKOFF_MS_CONFIG, (long) timeoutMs);
    props.put(AdminClientConfig.RECONNECT_BACKOFF_MAX_MS_CONFIG, (long) timeoutMs);
    var admin = Admin.create(props);
    try {
      var nodes = admin.describeCluster(new DescribeClusterOptions().timeoutMs(timeoutMs))
          .nodes()
          .get(timeoutMs, TimeUnit.MILLISECONDS);
      if (nodes.isEmpty()) {
        throw new IllegalStateException("Kafka reported no brokers");
      }
    } finally {
      admin.close(Duration.ZERO);
    }
  }

  KafkaTransportProtocol makeProtocol(TopicDefinition topic, String groupId) {
    var protocol = new KafkaTransportProtocol();
    protocol.setBrokerHostname(firstEndpoint.getHost());
    protocol.setKafkaPort(firstEndpoint.getPort());
    protocol.setBootstrapServers(bootstrapServers);
    protocol.setTopicDefinition(topic);
    protocol.setGroupId(groupId);
    return protocol;
  }
}
