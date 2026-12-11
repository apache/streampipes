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

import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InternalBrokerTest {

  private static final BrokerConnectionSettings NATS =
      new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222")));

  @Test
  void producersAndConsumersAreCreatedByTopic() {
    var connector = new RecordingConnector();
    var broker = new InternalBroker(NATS, connector);

    broker.producer(new SimpleTopicDefinition("out"));
    broker.consumer(new SimpleTopicDefinition("in"), "sp-p-e-0");
    broker.consumer(new SimpleTopicDefinition("in"), null);

    assertEquals(List.of("producer:out", "consumer:in:sp-p-e-0", "consumer:in:null"), connector.calls);
  }

  @Test
  void topicIsRequired() {
    var broker = new InternalBroker(NATS, new RecordingConnector());

    assertThrows(IllegalArgumentException.class, () -> broker.producer(null));
    assertThrows(IllegalArgumentException.class, () -> broker.consumer(new SimpleTopicDefinition(" "), null));
  }
}
