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

package org.apache.streampipes.messaging.internal;

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.model.grounding.TopicDefinition;

import java.util.Objects;
import java.util.Optional;

/**
 * The internal event broker of this process.
 *
 * <p>Created once the effective settings are known: at startup in core, after registration
 * in extension services. Producers and consumers for the internal event bus are obtained
 * from here by topic; connection fields of an event grounding are not used.</p>
 */
public final class InternalBroker {

  private final BrokerConnectionSettings settings;
  private final InternalBrokerConnector connector;

  public InternalBroker(BrokerConnectionSettings settings, InternalBrokerConnector connector) {
    this.settings = Objects.requireNonNull(settings);
    this.connector = Objects.requireNonNull(connector);
  }

  public BrokerConnectionSettings getSettings() {
    return settings;
  }

  public EventProducer producer(TopicDefinition topic) {
    return connector.producer(requireTopic(topic));
  }

  /**
   * Creates a consumer for a topic.
   *
   * @param subscriptionId see {@link InternalBrokerConnector#consumer(TopicDefinition, String)}
   */
  public EventConsumer consumer(TopicDefinition topic, String subscriptionId) {
    return connector.consumer(requireTopic(topic), subscriptionId);
  }

  /**
   * The connection check of the broker module, if it provides one.
   */
  public Optional<BrokerConnectionCheck> connectionCheck() {
    return connector.connectionCheck();
  }

  private static TopicDefinition requireTopic(TopicDefinition topic) {
    if (topic == null || topic.getActualTopicName() == null || topic.getActualTopicName().isBlank()) {
      throw new IllegalArgumentException("A topic is required to use the internal broker");
    }
    return topic;
  }
}
