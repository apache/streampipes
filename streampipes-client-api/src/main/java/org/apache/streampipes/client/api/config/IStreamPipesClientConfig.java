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

package org.apache.streampipes.client.api.config;

import org.apache.streampipes.messaging.SpProtocolDefinitionFactory;

import org.apache.http.Header;

import java.util.List;
import java.util.Set;

public interface IStreamPipesClientConfig {

  void addTransportProtocol(SpProtocolDefinitionFactory<?> protocolDefinitionFactory);

  void addCustomHeader(String name, String value);

  Set<Header> getCustomHeaders();

  ClientConnectionUrlResolver getConnectionConfig();

  /**
   * Configures the internal event broker used by live subscriptions and producers of this
   * client, for clients that run outside a StreamPipes service. Explicitly set local broker
   * variables (e.g. {@code SP_NATS_HOST}, {@code SP_NATS_TOKEN}) apply on top of the given
   * endpoints. Register the messaging protocol with {@link #addTransportProtocol} first.
   *
   * <p>Without this configuration, and outside a StreamPipes service, the client connects to
   * the broker named in the event grounding. That fallback is removed once groundings no
   * longer contain connection details.</p>
   *
   * @param protocolId protocol id of the deployment's internal broker, e.g. {@code nats}
   * @param endpoints  broker endpoints, e.g. {@code nats://localhost:4222}
   * @throws IllegalStateException if this process already uses a different internal broker
   */
  default void configureInternalBroker(String protocolId, List<String> endpoints) {
    throw new UnsupportedOperationException("This client configuration cannot configure an internal broker");
  }
}
