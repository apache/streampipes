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

import org.apache.streampipes.dataformat.SpDataFormatDefinition;
import org.apache.streampipes.dataformat.SpDataFormatManager;
import org.apache.streampipes.extensions.api.connect.IAdapterPipelineElement;
import org.apache.streampipes.extensions.api.monitoring.SpMonitoringManager;
import org.apache.streampipes.extensions.management.monitoring.ExtensionsLogger;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.grounding.TransportProtocol;

import java.util.Map;

/**
 * Publishes the normalized adapter output to the topic of the adapter's stream on the
 * internal broker. Connection fields of the event grounding are not used.
 */
public class SendToBrokerAdapterSink implements IAdapterPipelineElement, AutoCloseable {

  protected AdapterDescription adapterDescription;
  protected SpDataFormatDefinition dataFormatDefinition;
  protected TransportProtocol protocol;
  private final EventProducer producer;

  public SendToBrokerAdapterSink(AdapterDescription adapterDescription) {
    this(adapterDescription, InternalBrokers.INSTANCE.get());
  }

  SendToBrokerAdapterSink(AdapterDescription adapterDescription, InternalBroker broker) {
    this.adapterDescription = adapterDescription;
    this.protocol = adapterDescription
        .getEventGrounding()
        .getTransportProtocol();
    this.producer = broker.producer(protocol.getTopicDefinition());
    this.dataFormatDefinition = SpDataFormatManager.getFormatDefinition();
    producer.connect();
  }

  @Override
  public Map<String, Object> process(Map<String, Object> event) {
    try {
      if (event != null) {
        byte[] data = dataFormatDefinition.fromMap(event);
        sendToBroker(data);
        SpMonitoringManager.INSTANCE.increaseOutCounter(
                adapterDescription.getElementId(),
                data.length,
                System.currentTimeMillis());
      }
    } catch (RuntimeException e) {
      new ExtensionsLogger(adapterDescription.getElementId()).error(e);
    }
    return null;
  }

  protected void sendToBroker(byte[] event) throws RuntimeException {
    producer.publish(event);
  }

  @Override
  public void close() {
    producer.disconnect();
  }
}
