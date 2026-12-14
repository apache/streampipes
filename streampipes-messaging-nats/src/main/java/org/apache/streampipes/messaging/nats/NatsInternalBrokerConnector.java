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
import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.BrokerConnectionCheck;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.model.grounding.TopicDefinition;
import org.apache.streampipes.model.nats.NatsConfig;

import io.nats.client.Nats;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Internal broker connector for NATS. All endpoints are used as the server list; the token is
 * read from the local {@code SP_NATS_TOKEN}. Every consumer receives all messages of its
 * subject: NATS consumers do not share a subscription.
 */
class NatsInternalBrokerConnector implements InternalBrokerConnector {

  private final List<URI> servers;
  private final String token;

  NatsInternalBrokerConnector(BrokerConnectionSettings settings, Environment environment) {
    this.servers = settings.endpoints();
    this.token = NatsInternalBrokerEndpoints.token(environment).orElse(null);
  }

  @Override
  public EventProducer producer(TopicDefinition topic) {
    return new NatsPublisher(makeConfig(topic), token);
  }

  @Override
  public EventConsumer consumer(TopicDefinition topic, String subscriptionId) {
    return new NatsConsumer(makeConfig(topic), token);
  }

  @Override
  public Optional<BrokerConnectionCheck> connectionCheck() {
    return Optional.of(this::checkConnection);
  }

  /**
   * Opens and closes a connection without reconnecting.
   */
  void checkConnection(Duration timeout) throws IOException, InterruptedException {
    var options = NatsInternalBrokerEndpoints.optionsBuilder(servers, token)
        .connectionTimeout(timeout)
        .noReconnect()
        .build();
    Nats.connect(options).close();
  }

  String token() {
    return token;
  }

  NatsConfig makeConfig(TopicDefinition topic) {
    var config = new NatsConfig();
    config.setNatsUrls(NatsInternalBrokerEndpoints.toUrlList(servers));
    config.setSubject(topic.getActualTopicName());
    return config;
  }
}
