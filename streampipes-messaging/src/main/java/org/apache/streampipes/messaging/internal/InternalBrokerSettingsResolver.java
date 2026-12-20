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

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.messaging.SpProtocolManager;
import org.apache.streampipes.model.extensions.svcdiscovery.InternalBrokerDefaults;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Resolves the effective internal broker settings of a process.
 *
 * <p>Core uses its local configuration. Extension services merge the defaults returned by
 * core during registration with explicitly set local values; explicit local values win,
 * built-in defaults apply only when core supplied no endpoint.</p>
 */
public class InternalBrokerSettingsResolver {

  private final Function<String, Optional<InternalBrokerSupport>> supportLookup;
  private final Environment environment;

  public InternalBrokerSettingsResolver(Environment environment) {
    this(SpProtocolManager.INSTANCE::findInternalBrokerSupport, environment);
  }

  InternalBrokerSettingsResolver(Function<String, Optional<InternalBrokerSupport>> supportLookup,
                                 Environment environment) {
    this.supportLookup = supportLookup;
    this.environment = environment;
  }

  /**
   * Settings of a process that selects the protocol itself (core).
   */
  public BrokerConnectionSettings resolveLocal(String protocolId) {
    var support = supportLookup.apply(protocolId).orElseThrow(() -> new IllegalStateException(
        "The configured internal broker protocol '" + protocolId + "' is not available; "
            + "check SP_PRIORITIZED_PROTOCOL and the registered messaging protocols"));
    var endpoints = support.readLocalEndpoint(environment).applyTo(List.of());
    return new BrokerConnectionSettings(protocolId, endpoints);
  }

  /**
   * Creates the broker for resolved settings. Does not connect.
   */
  public InternalBroker createBroker(BrokerConnectionSettings settings) {
    var support = supportLookup.apply(settings.protocolId()).orElseThrow(() -> new IllegalStateException(
        "Internal broker protocol '" + settings.protocolId() + "' is not available"));
    return new InternalBroker(settings, support.makeConnector(settings, environment));
  }

  /**
   * Settings of an extension service, based on the defaults core returned at registration.
   */
  public BrokerConnectionSettings resolve(InternalBrokerDefaults defaults) {
    if (defaults == null || defaults.getProtocolId() == null || defaults.getProtocolId().isBlank()) {
      throw new IllegalStateException("Core did not return an internal broker configuration");
    }
    var protocolId = defaults.getProtocolId();
    var support = supportLookup.apply(protocolId).orElseThrow(() -> new IllegalStateException(
        "Core uses internal broker protocol '" + protocolId + "', which this service does not support"));
    List<URI> received = defaults.getEndpoints() == null
        ? List.of()
        : defaults.getEndpoints().stream().map(BrokerConnectionSettings::parseEndpoint).toList();
    var endpoints = support.readLocalEndpoint(environment).applyTo(received);
    return new BrokerConnectionSettings(protocolId, endpoints);
  }
}
