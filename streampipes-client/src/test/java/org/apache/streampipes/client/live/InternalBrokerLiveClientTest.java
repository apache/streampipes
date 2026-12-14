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

package org.apache.streampipes.client.live;

import org.apache.streampipes.client.model.StreamPipesClientConfig;
import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.InternalEventProcessor;
import org.apache.streampipes.messaging.SpProtocolDefinition;
import org.apache.streampipes.messaging.SpProtocolDefinitionFactory;
import org.apache.streampipes.messaging.SpProtocolManager;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.messaging.internal.InternalBrokerSupport;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.messaging.internal.LocalBrokerEndpoint;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;
import org.apache.streampipes.model.grounding.TopicDefinition;
import org.apache.streampipes.model.grounding.TransportProtocol;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InternalBrokerLiveClientTest {

  private static final BrokerConnectionSettings SETTINGS =
      new BrokerConnectionSettings("client-test", List.of(URI.create("test://broker:1234")));

  private final RecordingConnector connector = new RecordingConnector();
  private final TestProtocolFactory protocolFactory = new TestProtocolFactory();

  @AfterEach
  void reset() {
    InternalBrokers.INSTANCE.reset();
    SpProtocolManager.INSTANCE.unregister(protocolFactory);
  }

  @Test
  void subscriptionUsesTopicOnConfiguredBrokerWithIndependentSubscription() {
    InternalBrokers.INSTANCE.configure(new InternalBroker(SETTINGS, connector));

    new SubscriptionManager(grounding(), event -> { }).subscribe().unsubscribe();

    assertEquals(List.of("consumer:live-topic:null"), connector.calls);
  }

  @Test
  void producerUsesTopicOnConfiguredBroker() {
    InternalBrokers.INSTANCE.configure(new InternalBroker(SETTINGS, connector));

    new ProducerManager(grounding()).makeProducer().close();

    assertEquals(List.of("producer:live-topic"), connector.calls);
  }

  @Test
  void subscriptionAndProducerRequireAConfiguredBroker() {
    assertThrows(SpRuntimeException.class, () -> new SubscriptionManager(grounding(), event -> { }).subscribe());
    assertThrows(SpRuntimeException.class, () -> new ProducerManager(grounding()).makeProducer());
  }

  @Test
  void clientConfigConfiguresBrokerOnceAndRejectsADifferentOne() {
    var config = new StreamPipesClientConfig(null);
    config.addTransportProtocol(protocolFactory);

    config.configureInternalBroker("client-test", List.of("test://broker:1234"));
    assertDoesNotThrow(() -> config.configureInternalBroker("client-test", List.of("test://broker:1234")));

    assertEquals(SETTINGS, InternalBrokers.INSTANCE.get().getSettings());
    assertThrows(IllegalStateException.class,
        () -> config.configureInternalBroker("client-test", List.of("test://other:1234")));
  }

  private static EventGrounding grounding() {
    return new EventGrounding(new SimpleTopicDefinition("live-topic"));
  }

  private static class RecordingConnector implements InternalBrokerConnector {

    private final List<String> calls = new ArrayList<>();

    @Override
    public EventProducer producer(TopicDefinition topic) {
      calls.add("producer:" + topic.getActualTopicName());
      return new EventProducer() {
        @Override
        public void connect() {
        }

        @Override
        public void publish(byte[] event) {
        }

        @Override
        public void disconnect() {
        }

        @Override
        public boolean isConnected() {
          return false;
        }
      };
    }

    @Override
    public EventConsumer consumer(TopicDefinition topic, String subscriptionId) {
      calls.add("consumer:" + topic.getActualTopicName() + ":" + subscriptionId);
      return new EventConsumer() {
        @Override
        public void connect(InternalEventProcessor<byte[]> eventProcessor) {
        }

        @Override
        public void disconnect() {
        }

        @Override
        public boolean isConnected() {
          return false;
        }
      };
    }
  }

  private static class TestProtocolFactory extends SpProtocolDefinitionFactory<TestProtocol>
      implements InternalBrokerSupport {

    @Override
    public TransportProtocol getTransportProtocol() {
      return new TestProtocol();
    }

    @Override
    public String getTransportProtocolClass() {
      return TestProtocol.class.getCanonicalName();
    }

    @Override
    public SpProtocolDefinition<TestProtocol> createInstance() {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getInternalBrokerProtocolId() {
      return "client-test";
    }

    @Override
    public LocalBrokerEndpoint readLocalEndpoint(Environment environment) {
      return new LocalBrokerEndpoint(List.of(URI.create("test://localhost:1")), null, null, null);
    }

    @Override
    public InternalBrokerConnector makeConnector(BrokerConnectionSettings settings, Environment environment) {
      return new RecordingConnector();
    }
  }

  private static class TestProtocol extends TransportProtocol {
    @Override
    public String protocolId() {
      return "client-test";
    }
  }
}
