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

package org.apache.streampipes.extensions.management.connect.adapter.preprocessing.elements;

import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.NatsTransportProtocol;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SendToBrokerAdapterSinkTest {

  @Test
  void publishesToTopicOfAdapterStreamOnInternalBroker() {
    var producer = mock(EventProducer.class);
    var connector = mock(InternalBrokerConnector.class);
    when(connector.producer(any())).thenReturn(producer);
    var broker = new InternalBroker(
        new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222"))), connector);

    var sink = new SendToBrokerAdapterSink(adapter(), broker);
    sink.process(Map.of("value", 1));
    sink.close();

    // The grounding names another broker; only its topic is used.
    verify(connector).producer(argThat(topic -> "adapter-topic".equals(topic.getActualTopicName())));
    verify(producer).connect();
    verify(producer).publish(any());
    verify(producer).disconnect();
  }

  private static AdapterDescription adapter() {
    var grounding = new EventGrounding();
    grounding.setTransportProtocol(new NatsTransportProtocol("other-broker", 4223, "adapter-topic"));
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    adapter.setEventGrounding(grounding);
    return adapter;
  }
}
