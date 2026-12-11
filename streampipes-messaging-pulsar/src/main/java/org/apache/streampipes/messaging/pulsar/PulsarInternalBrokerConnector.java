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

package org.apache.streampipes.messaging.pulsar;

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.model.grounding.PulsarTransportProtocol;
import org.apache.streampipes.model.grounding.TopicDefinition;

import java.util.stream.Collectors;

/**
 * Internal broker connector for Pulsar. All endpoints form one service URL, e.g.
 * {@code pulsar://host1:6650,host2:6650}, using the scheme of the first endpoint.
 */
class PulsarInternalBrokerConnector implements InternalBrokerConnector {

  private final String serviceUrl;

  PulsarInternalBrokerConnector(BrokerConnectionSettings settings) {
    var endpoints = settings.endpoints();
    this.serviceUrl = endpoints.get(0).getScheme() + "://" + endpoints.stream()
        .map(endpoint -> endpoint.getHost() + ":" + endpoint.getPort())
        .collect(Collectors.joining(","));
  }

  @Override
  public EventProducer producer(TopicDefinition topic) {
    return new PulsarProducer(makeProtocol(topic));
  }

  @Override
  public EventConsumer consumer(TopicDefinition topic, String subscriptionId) {
    return new PulsarConsumer(makeProtocol(topic));
  }

  PulsarTransportProtocol makeProtocol(TopicDefinition topic) {
    return new PulsarTransportProtocol(serviceUrl, topic);
  }
}
