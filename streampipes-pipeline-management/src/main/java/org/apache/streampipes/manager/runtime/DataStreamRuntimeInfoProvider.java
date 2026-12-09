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

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.dataformat.SpDataFormatManager;
import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.SpDataStream;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DataStreamRuntimeInfoProvider {

  private final InternalBroker broker;
  private final Map<String, SpDataStream> dataStreams;
  private final List<EventConsumer> consumers;
  private final Map<String, Map<String, Object>> latestEvents;

  public DataStreamRuntimeInfoProvider(Map<String, SpDataStream> dataStreams) {
    this(dataStreams, InternalBrokers.INSTANCE.get());
  }

  DataStreamRuntimeInfoProvider(Map<String, SpDataStream> dataStreams, InternalBroker broker) {
    this.dataStreams = dataStreams;
    this.consumers = new ArrayList<>();
    this.broker = broker;
    this.latestEvents = new ConcurrentHashMap<>();
  }

  public void startConsuming() throws SpRuntimeException {
    dataStreams.forEach((id, dataStream) -> {
      var topic = dataStream.getEventGrounding().getTransportProtocol().getTopicDefinition();
      var converter = new SpDataFormatConverter(SpDataFormatManager.getFormatDefinition());
      // An independent subscription: the preview must not take events from pipeline consumers.
      var consumer = broker.consumer(topic, null);
      consumers.add(consumer);
      consumer.connect(event -> {
        var deserializedEvent = converter.convert(event);
        this.latestEvents.put(id, deserializedEvent);
      });
    });
  }

  public Map<String, Map<String, Object>> getLatestEvents() {
    return Map.copyOf(latestEvents);
  }

  public void close() {
    RuntimeException failure = null;
    for (var consumer : consumers) {
      try {
        consumer.disconnect();
      } catch (RuntimeException e) {
        if (failure == null) {
          failure = e;
        } else if (failure != e) {
          failure.addSuppressed(e);
        }
      }
    }
    consumers.clear();
    if (failure != null) {
      throw failure;
    }
  }
}
