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
package org.apache.streampipes.messaging.mqtt;

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.messaging.SpProtocolDefinition;
import org.apache.streampipes.messaging.SpProtocolDefinitionFactory;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.messaging.internal.InternalBrokerSupport;
import org.apache.streampipes.messaging.internal.LocalBrokerEndpoint;
import org.apache.streampipes.model.grounding.MqttTransportProtocol;
import org.apache.streampipes.model.grounding.TransportProtocol;

public class SpMqttProtocolFactory extends SpProtocolDefinitionFactory<MqttTransportProtocol>
    implements InternalBrokerSupport {

  @Override
  public TransportProtocol getTransportProtocol() {
    return new MqttTransportProtocol();
  }

  @Override
  public String getTransportProtocolClass() {
    return MqttTransportProtocol.class.getCanonicalName();
  }

  @Override
  public SpProtocolDefinition<MqttTransportProtocol> createInstance() {
    return new SpMqttProtocol();
  }

  @Override
  public String getInternalBrokerProtocolId() {
    return MqttTransportProtocol.BROKER_ID;
  }

  @Override
  public LocalBrokerEndpoint readLocalEndpoint(Environment environment) {
    return LocalBrokerEndpoint.fromHostAndPort("tcp", environment.getMqttHost(), environment.getMqttPort());
  }

  @Override
  public InternalBrokerConnector makeConnector(BrokerConnectionSettings settings, Environment environment) {
    return new MqttInternalBrokerConnector(settings);
  }
}
