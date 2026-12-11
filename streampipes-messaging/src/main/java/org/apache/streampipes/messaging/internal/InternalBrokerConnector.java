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

import java.util.Optional;

/**
 * Creates producers and consumers for the internal event broker of a deployment.
 *
 * <p>Implemented by each broker module. Creating a producer or consumer does not connect it.</p>
 */
public interface InternalBrokerConnector {

  EventProducer producer(TopicDefinition topic);

  /**
   * Creates a consumer for a topic.
   *
   * @param topic          the topic to consume
   * @param subscriptionId identity of the subscription, used by brokers that share consumption
   *                       among consumers with the same identity (the Kafka consumer group);
   *                       {@code null} for an independent subscription
   */
  EventConsumer consumer(TopicDefinition topic, String subscriptionId);

  /**
   * The connection check of this broker module, if it provides one.
   */
  default Optional<BrokerConnectionCheck> connectionCheck() {
    return Optional.empty();
  }
}
