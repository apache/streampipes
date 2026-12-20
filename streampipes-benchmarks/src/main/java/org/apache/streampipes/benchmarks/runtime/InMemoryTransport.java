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


package org.apache.streampipes.benchmarks.runtime;

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.InternalEventProcessor;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.grounding.TopicDefinition;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory internal broker for runtime benchmarks.
 */
final class InMemoryTransport implements InternalBrokerConnector {

  private static final Map<String, InternalEventProcessor<byte[]>> RECIPIENTS = new HashMap<>();
  private static final BrokerConnectionSettings SETTINGS =
      new BrokerConnectionSettings("in-memory", List.of(URI.create("memory://localhost:1")));
  private static boolean registered;
  private static int producers;

  static void register() {
    if (!registered) {
      if (InternalBrokers.INSTANCE.current().isPresent()) {
        throw new IllegalStateException("Benchmark requires an isolated JVM without a configured internal broker");
      }
      InternalBrokers.INSTANCE.configure(new InternalBroker(SETTINGS, new InMemoryTransport()));
      registered = true;
    }
    assertDisconnected();
  }

  static void deliver(String topic, byte[] event) {
    var recipient = RECIPIENTS.get(topic);
    if (recipient == null) {
      throw new AssertionError("No recipient for " + topic);
    }
    try {
      recipient.onEvent(event);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AssertionError("Benchmark delivery interrupted", e);
    }
  }

  static void assertDisconnected() {
    if (!RECIPIENTS.isEmpty() || producers != 0) {
      throw new AssertionError("Runtime left transport connections open");
    }
  }

  @Override
  public EventConsumer consumer(TopicDefinition topicDefinition, String subscriptionId) {
    String topic = topicDefinition.getActualTopicName();
    return new EventConsumer() {
      private boolean connected;

      @Override
      public void connect(InternalEventProcessor<byte[]> processor) {
        if (RECIPIENTS.putIfAbsent(topic, processor) != null) {
          throw new AssertionError("Duplicate recipient for " + topic);
        }
        connected = true;
      }

      @Override
      public void disconnect() {
        RECIPIENTS.remove(topic);
        connected = false;
      }

      @Override
      public boolean isConnected() {
        return connected;
      }
    };
  }

  @Override
  public EventProducer producer(TopicDefinition topicDefinition) {
    String topic = topicDefinition.getActualTopicName();
    return new EventProducer() {
      private boolean connected;

      @Override
      public void connect() {
        connected = true;
        producers++;
      }

      @Override
      public void publish(byte[] event) {
        if (!connected) {
          throw new AssertionError("Producer is disconnected");
        }
        deliver(topic, event);
      }

      @Override
      public void disconnect() {
        connected = false;
        producers--;
      }

      @Override
      public boolean isConnected() {
        return connected;
      }
    };
  }
}
