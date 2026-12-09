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
package org.apache.streampipes.manager.runtime;

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.InternalEventProcessor;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.KafkaTransportProtocol;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataStreamRuntimeInfoProviderTest {

  private static final BrokerConnectionSettings NATS =
      new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222")));

  @Test
  void snapshotsRemainStableWhileBrokerThreadPublishes() throws Exception {
    var consumer = mock(EventConsumer.class);
    var connector = connector(consumer);
    var provider = new DataStreamRuntimeInfoProvider(Map.of("adapter", stream("adapter-topic")), broker(connector));
    provider.startConsuming();
    try (var executor = Executors.newSingleThreadExecutor()) {
      ArgumentCaptor<InternalEventProcessor<byte[]>> processor = ArgumentCaptor.captor();
      verify(consumer).connect(processor.capture());
      var emptySnapshot = provider.getLatestEvents();
      executor.submit(() -> {
        processor.getValue().onEvent("{\"value\":1}".getBytes(StandardCharsets.UTF_8));
        return null;
      }).get();
      var firstSnapshot = provider.getLatestEvents();
      executor.submit(() -> {
        processor.getValue().onEvent("{\"value\":2}".getBytes(StandardCharsets.UTF_8));
        return null;
      }).get();

      assertEquals(Map.of(), emptySnapshot);
      assertEquals(Map.of("adapter", Map.of("value", 1)), firstSnapshot);
      assertEquals(Map.of("adapter", Map.of("value", 2)), provider.getLatestEvents());
      assertThrows(UnsupportedOperationException.class, () -> firstSnapshot.clear());
    } finally {
      provider.close();
    }
    verify(consumer).disconnect();
  }

  @Test
  void consumesTopicOfGroundingWithIndependentSubscription() {
    var consumer = mock(EventConsumer.class);
    var connector = connector(consumer);
    var stream = stream("adapter-topic");
    // Connection fields of the grounding point elsewhere; only the topic is used.
    var provider = new DataStreamRuntimeInfoProvider(Map.of("adapter", stream), broker(connector));

    provider.startConsuming();
    provider.close();

    verify(connector).consumer(argThat(topic -> "adapter-topic".equals(topic.getActualTopicName())), isNull());
  }

  @Test
  void partialStartupFailureClosesBothConsumersEvenIfOneCloseFails() {
    var first = mock(EventConsumer.class);
    var second = mock(EventConsumer.class);
    doThrow(new IllegalStateException("Connect failed")).when(second).connect(any());
    doThrow(new IllegalStateException("Disconnect failed")).when(first).disconnect();
    var streams = new LinkedHashMap<String, SpDataStream>();
    streams.put("first", stream("first-topic"));
    streams.put("second", stream("second-topic"));
    var provider = new DataStreamRuntimeInfoProvider(streams, broker(connector(first, second)));
    var cleanup = mock(ClientDisconnectCallback.class);

    assertThrows(IllegalStateException.class,
        () -> new RateLimitedRuntimeInfoProvider(provider, cleanup).streamOutput(new ByteArrayOutputStream()));

    verify(first).disconnect();
    verify(second).disconnect();
    verify(cleanup).onClientDisconnect();
  }

  private SpDataStream stream(String topic) {
    var stream = new SpDataStream();
    var grounding = new EventGrounding();
    grounding.setTransportProtocol(new KafkaTransportProtocol("other-broker", 9999, topic));
    stream.setEventGrounding(grounding);
    return stream;
  }

  private InternalBrokerConnector connector(EventConsumer first, EventConsumer... remaining) {
    var connector = mock(InternalBrokerConnector.class);
    when(connector.consumer(any(SimpleTopicDefinition.class), isNull())).thenReturn(first, remaining);
    return connector;
  }

  private InternalBroker broker(InternalBrokerConnector connector) {
    return new InternalBroker(NATS, connector);
  }
}
