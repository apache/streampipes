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

package org.apache.streampipes.messaging.nats;

import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.InternalEventProcessor;
import org.apache.streampipes.model.grounding.NatsTransportProtocol;
import org.apache.streampipes.model.nats.NatsConfig;

import io.nats.client.Connection;

import java.io.IOException;
import java.util.function.Consumer;

public class NatsConsumer extends AbstractNatsConnector implements EventConsumer {

  private NatsConfig natsConfig;
  private NatsTransportProtocol protocol;
  private String token;

  public NatsConsumer(NatsTransportProtocol protocol) {
    this.protocol = protocol;
  }

  public NatsConsumer(NatsConfig natsConfig) {
    this.natsConfig = natsConfig;
  }

  /**
   * Consumer that authenticates with a token in addition to the settings of the config.
   */
  public NatsConsumer(NatsConfig natsConfig, String token) {
    this.natsConfig = natsConfig;
    this.token = token;
  }

  public void connect(NatsConfig natsConfig,
                      InternalEventProcessor<byte[]> eventProcessor) throws IOException, InterruptedException {
    this.natsConfig = natsConfig;
    this.protocol = null;
    connect(eventProcessor);
  }

  @Override
  public void connect(InternalEventProcessor<byte[]> eventProcessor) {
    Consumer<Connection> initializer = connection -> {
      var dispatcher = connection.createDispatcher(message -> eventProcessor.onEvent(message.getData()));
      dispatcher.subscribe(subject);
    };
    if (protocol != null) {
      makeBrokerConnection(protocol, initializer);
    } else {
      makeBrokerConnection(natsConfig, token, initializer);
    }
  }

  @Override
  public void disconnect() {
    // Closing the connection also closes its dispatchers, including during reconnect.
    super.disconnect();
  }
}
