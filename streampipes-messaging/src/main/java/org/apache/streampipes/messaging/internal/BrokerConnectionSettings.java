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

import org.apache.streampipes.model.extensions.svcdiscovery.InternalBrokerDefaults;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;

/**
 * Effective connection settings of the internal event broker of this process.
 *
 * <p>Holds the protocol selected for the deployment and the endpoints this process uses to
 * reach the broker. Credentials are not part of it: broker modules read them from the local
 * configuration of the process.</p>
 */
public record BrokerConnectionSettings(String protocolId, List<URI> endpoints) {

  public BrokerConnectionSettings {
    if (protocolId == null || protocolId.isBlank()) {
      throw new IllegalArgumentException("No internal broker protocol is configured");
    }
    if (endpoints == null || endpoints.isEmpty()) {
      throw new IllegalArgumentException("No endpoint is configured for internal broker protocol " + protocolId);
    }
    endpoints = List.copyOf(endpoints);
    endpoints.forEach(BrokerConnectionSettings::validateEndpoint);
  }

  /**
   * Parses an endpoint given as text, as received from core during registration.
   */
  public static URI parseEndpoint(String endpoint) {
    Objects.requireNonNull(endpoint, "Internal broker endpoint must not be null");
    try {
      return new URI(endpoint.trim());
    } catch (URISyntaxException e) {
      throw new IllegalArgumentException("Invalid internal broker endpoint: " + e.getReason());
    }
  }

  public InternalBrokerDefaults toRegistrationDefaults() {
    return new InternalBrokerDefaults(protocolId, endpoints.stream().map(URI::toString).toList());
  }

  private static void validateEndpoint(URI endpoint) {
    Objects.requireNonNull(endpoint, "Internal broker endpoint must not be null");
    if (endpoint.getRawUserInfo() != null) {
      // Do not echo the endpoint: it contains credentials.
      throw new IllegalArgumentException("Internal broker endpoints must not contain credentials");
    }
    if (endpoint.getScheme() == null || endpoint.getHost() == null) {
      throw new IllegalArgumentException("Internal broker endpoint " + endpoint + " needs a scheme and a host");
    }
    if (endpoint.getPort() < 1 || endpoint.getPort() > 65535) {
      throw new IllegalArgumentException("Internal broker endpoint " + endpoint + " needs a port between 1 and 65535");
    }
    var path = endpoint.getRawPath();
    if ((path != null && !path.isEmpty() && !"/".equals(path))
        || endpoint.getRawQuery() != null
        || endpoint.getRawFragment() != null) {
      throw new IllegalArgumentException("Internal broker endpoint " + endpoint
          + " must not contain a path, query or fragment");
    }
  }
}
