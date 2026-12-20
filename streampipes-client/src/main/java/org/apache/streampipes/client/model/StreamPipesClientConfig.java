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
package org.apache.streampipes.client.model;

import org.apache.streampipes.client.api.config.ClientConnectionUrlResolver;
import org.apache.streampipes.client.api.config.IStreamPipesClientConfig;
import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.messaging.SpProtocolDefinitionFactory;
import org.apache.streampipes.messaging.SpProtocolManager;
import org.apache.streampipes.messaging.internal.InternalBrokerSettingsResolver;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.extensions.svcdiscovery.InternalBrokerDefaults;

import org.apache.http.Header;
import org.apache.http.message.BasicHeader;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StreamPipesClientConfig implements IStreamPipesClientConfig {

  private final ClientConnectionUrlResolver connectionConfig;
  private final Set<Header> customHeaders;

  public StreamPipesClientConfig(ClientConnectionUrlResolver connectionConfig) {
    this.connectionConfig = connectionConfig;
    this.customHeaders = new HashSet<>();
  }

  @Override
  public void addTransportProtocol(SpProtocolDefinitionFactory<?> protocolDefinitionFactory) {
    SpProtocolManager.INSTANCE.register(protocolDefinitionFactory);
  }

  @Override
  public void addCustomHeader(String name, String value) {
    customHeaders.add(new BasicHeader(name, value));
  }

  @Override
  public Set<Header> getCustomHeaders() {
    return customHeaders;
  }

  @Override
  public ClientConnectionUrlResolver getConnectionConfig() {
    return connectionConfig;
  }

  @Override
  public void configureInternalBroker(String protocolId, List<String> endpoints) {
    var resolver = new InternalBrokerSettingsResolver(Environments.getEnvironment());
    var settings = resolver.resolve(new InternalBrokerDefaults(protocolId, endpoints));
    if (InternalBrokers.INSTANCE.configure(resolver.createBroker(settings))
        == InternalBrokers.ConfigurationResult.CHANGED) {
      throw new IllegalStateException("This process already uses a different internal broker");
    }
  }
}
