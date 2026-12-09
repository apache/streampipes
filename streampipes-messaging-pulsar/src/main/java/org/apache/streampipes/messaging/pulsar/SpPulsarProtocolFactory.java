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
package org.apache.streampipes.messaging.pulsar;

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.messaging.SpProtocolDefinition;
import org.apache.streampipes.messaging.SpProtocolDefinitionFactory;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.messaging.internal.InternalBrokerSupport;
import org.apache.streampipes.messaging.internal.LocalBrokerEndpoint;
import org.apache.streampipes.model.grounding.PulsarTransportProtocol;
import org.apache.streampipes.model.grounding.TransportProtocol;

import java.util.Map;

public class SpPulsarProtocolFactory extends SpProtocolDefinitionFactory<PulsarTransportProtocol>
    implements InternalBrokerSupport {

  /** Ports the Pulsar client assumes for a service URL host without one. */
  private static final Map<String, Integer> DEFAULT_PORTS = Map.of("pulsar", 6650, "pulsar+ssl", 6651);

  @Override
  public TransportProtocol getTransportProtocol() {
    return new PulsarTransportProtocol();
  }

  @Override
  public String getTransportProtocolClass() {
    return PulsarTransportProtocol.class.getCanonicalName();
  }

  @Override
  public SpProtocolDefinition<PulsarTransportProtocol> createInstance() {
    return new SpPulsarProtocol();
  }

  @Override
  public String getInternalBrokerProtocolId() {
    return PulsarTransportProtocol.BROKER_ID;
  }

  @Override
  public LocalBrokerEndpoint readLocalEndpoint(Environment environment) {
    return LocalBrokerEndpoint.fromUrl(environment.getPulsarUrl(), DEFAULT_PORTS);
  }

  @Override
  public InternalBrokerConnector makeConnector(BrokerConnectionSettings settings, Environment environment) {
    return new PulsarInternalBrokerConnector(settings);
  }
}
