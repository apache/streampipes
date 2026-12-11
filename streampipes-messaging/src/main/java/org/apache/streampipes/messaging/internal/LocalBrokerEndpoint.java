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

import org.apache.streampipes.commons.constants.CustomEnvs;
import org.apache.streampipes.commons.environment.variable.EnvironmentVariable;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Internal broker endpoint configuration of the local process.
 *
 * @param builtInDefaults endpoints used when neither core nor the local configuration supplies one
 * @param host            explicitly configured host, or {@code null}
 * @param port            explicitly configured port, or {@code null}
 * @param urls            endpoints from an explicitly configured URL, or {@code null}; replace all other values
 */
public record LocalBrokerEndpoint(List<URI> builtInDefaults, String host, Integer port, List<URI> urls) {

  /**
   * Endpoint configured through separate host and port variables (NATS, Kafka, MQTT).
   */
  public static LocalBrokerEndpoint fromHostAndPort(String scheme,
                                                    EnvironmentVariable<String> hostVariable,
                                                    EnvironmentVariable<Integer> portVariable) {
    return fromHostAndPort(
        scheme,
        hostVariable.getDefault(),
        portVariable.getDefault(),
        explicitValue(hostVariable),
        explicitValue(portVariable),
        portVariable.getEnvVariableName());
  }

  static LocalBrokerEndpoint fromHostAndPort(String scheme,
                                             String defaultHost,
                                             int defaultPort,
                                             String explicitHost,
                                             String explicitPort,
                                             String portVariableName) {
    Integer port = null;
    if (explicitPort != null) {
      try {
        port = Integer.parseInt(explicitPort.trim());
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException(portVariableName + " must be a port number");
      }
    }
    return new LocalBrokerEndpoint(
        List.of(endpoint(scheme, defaultHost, defaultPort)),
        explicitHost == null ? null : explicitHost.trim(),
        port,
        null);
  }

  /**
   * Endpoint configured through a single URL variable (Pulsar). The URL may list several
   * hosts, e.g. {@code pulsar://host1:6650,host2:6650}; each becomes one endpoint.
   */
  public static LocalBrokerEndpoint fromUrl(EnvironmentVariable<String> urlVariable) {
    return fromUrl(urlVariable, Map.of());
  }

  /**
   * Endpoint configured through a single URL variable whose hosts may omit the port.
   *
   * @param defaultPorts the port used for a host without one, by URL scheme
   */
  public static LocalBrokerEndpoint fromUrl(EnvironmentVariable<String> urlVariable,
                                            Map<String, Integer> defaultPorts) {
    return fromUrl(urlVariable.getDefault(), explicitValue(urlVariable), defaultPorts);
  }

  static LocalBrokerEndpoint fromUrl(String defaultUrl, String explicitUrl) {
    return fromUrl(defaultUrl, explicitUrl, Map.of());
  }

  static LocalBrokerEndpoint fromUrl(String defaultUrl, String explicitUrl, Map<String, Integer> defaultPorts) {
    return new LocalBrokerEndpoint(
        splitUrl(defaultUrl, defaultPorts),
        null,
        null,
        explicitUrl == null ? null : splitUrl(explicitUrl, defaultPorts));
  }

  static List<URI> splitUrl(String url) {
    return splitUrl(url, Map.of());
  }

  static List<URI> splitUrl(String url, Map<String, Integer> defaultPorts) {
    var value = url.trim();
    var separator = value.indexOf("://");
    if (separator < 0) {
      return List.of(BrokerConnectionSettings.parseEndpoint(value));
    }
    var scheme = value.substring(0, separator + 3);
    var authority = value.substring(separator + 3);
    var trailingSlash = authority.endsWith("/");
    if (trailingSlash) {
      authority = authority.substring(0, authority.length() - 1);
    }
    return Arrays.stream(authority.split(","))
        .map(String::trim)
        .map(hostAndPort -> BrokerConnectionSettings.parseEndpoint(scheme + hostAndPort))
        .map(endpoint -> withDefaultPort(endpoint, defaultPorts))
        .toList();
  }

  private static URI withDefaultPort(URI endpoint, Map<String, Integer> defaultPorts) {
    var defaultPort = defaultPorts.get(endpoint.getScheme());
    if (endpoint.getPort() >= 0 || defaultPort == null || endpoint.getHost() == null) {
      return endpoint;
    }
    return endpoint(endpoint.getScheme(), endpoint.getHost(), defaultPort);
  }

  /**
   * Applies the explicit local values to the endpoints received from core.
   *
   * <p>An explicit URL replaces everything. An explicit host or port replaces the list by a
   * single endpoint based on the first received (or built-in) endpoint, keeping its scheme
   * and whichever of host and port was not set locally. Without explicit values the received
   * endpoints are used, or the built-in default when core supplied none.</p>
   */
  public List<URI> applyTo(List<URI> registrationDefaults) {
    if (urls != null) {
      return urls;
    }
    var base = registrationDefaults == null || registrationDefaults.isEmpty()
        ? builtInDefaults
        : registrationDefaults;
    if (host == null && port == null) {
      return base;
    }
    var first = base.get(0);
    return List.of(endpoint(
        first.getScheme(),
        host != null ? host : first.getHost(),
        port != null ? port : first.getPort()));
  }

  private static String explicitValue(EnvironmentVariable<?> variable) {
    if (!variable.exists()) {
      return null;
    }
    var value = CustomEnvs.getEnv(variable.getEnvVariableName());
    return value == null || value.isBlank() ? null : value;
  }

  private static URI endpoint(String scheme, String host, int port) {
    try {
      return new URI(scheme, null, host, port, null, null, null);
    } catch (URISyntaxException e) {
      throw new IllegalArgumentException("Invalid internal broker host: " + e.getReason());
    }
  }
}
