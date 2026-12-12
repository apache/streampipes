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

import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.model.grounding.NatsTransportProtocol;
import org.apache.streampipes.model.nats.NatsConfig;

public class NatsPublisher extends AbstractNatsConnector implements EventProducer {

  private final NatsTransportProtocol protocol;
  private final NatsConfig natsConfig;
  private final String token;

  public NatsPublisher(NatsTransportProtocol protocol) {
    this.protocol = protocol;
    this.natsConfig = null;
    this.token = null;
  }

  /**
   * Publisher for the subject of the config that authenticates with a token in addition to
   * the settings of the config.
   */
  public NatsPublisher(NatsConfig natsConfig, String token) {
    this.protocol = null;
    this.natsConfig = natsConfig;
    this.token = token;
  }

  @Override
  public void connect() {
    if (protocol != null) {
      makeBrokerConnection(protocol);
    } else {
      makeBrokerConnection(natsConfig, token, connection -> { });
    }
  }

  @Override
  public void publish(byte[] event) {
    publishEvent(event);
  }

  @Override
  public void disconnect() {
    super.disconnect();
  }
}
