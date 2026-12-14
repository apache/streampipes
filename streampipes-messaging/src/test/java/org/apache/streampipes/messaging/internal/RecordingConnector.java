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
import org.apache.streampipes.messaging.InternalEventProcessor;
import org.apache.streampipes.model.grounding.TopicDefinition;

import java.util.ArrayList;
import java.util.List;

/**
 * Connector that records which producers and consumers were requested.
 */
class RecordingConnector implements InternalBrokerConnector {

  final BrokerConnectionSettings settings;
  final List<String> calls = new ArrayList<>();

  RecordingConnector() {
    this(null);
  }

  RecordingConnector(BrokerConnectionSettings settings) {
    this.settings = settings;
  }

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
