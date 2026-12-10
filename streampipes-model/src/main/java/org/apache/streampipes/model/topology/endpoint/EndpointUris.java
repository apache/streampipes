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

package org.apache.streampipes.model.topology.endpoint;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Builds endpoint URIs in the form expected from {@code SupportsEndpointResolution}:
 * {@code scheme://host[:port][/path]} with lowercase scheme and host, without trailing slashes and
 * without user info, query or fragment.
 *
 * <p>Connectors pass their own default scheme and port, so that the same system gets the same URI
 * whether or not a user typed the port. Core does not change the URIs it receives.</p>
 */
public final class EndpointUris {

  private static final String SCHEME_SEPARATOR = "://";
  private static final Pattern USER_INFO = Pattern.compile("^([^:/?#]+://)[^@/?#]*@");
  private static final Pattern QUERY_OR_FRAGMENT = Pattern.compile("[?#].*$");

  private EndpointUris() {
  }

  /**
   * @param uri         URI with scheme
   * @param defaultPort port to add when the URI has none, or -1 for none
   * @return the URI in endpoint form, or null for a blank input
   * @throws IllegalArgumentException if the URI has no scheme
   */
  public static String of(String uri, int defaultPort) {
    return of(uri, null, defaultPort);
  }

  /**
   * @param uri           URI or bare {@code host[:port]}
   * @param defaultScheme scheme to add when the URI has none, or null to require one
   * @param defaultPort   port to add when the URI has none, or -1 for none
   * @return the URI in endpoint form, or null for a blank input
   * @throws IllegalArgumentException if the URI has no scheme and no default scheme is given
   */
  public static String of(String uri, String defaultScheme, int defaultPort) {
    if (uri == null || uri.isBlank()) {
      return null;
    }
    var value = uri.trim();
    if (!value.contains(SCHEME_SEPARATOR)) {
      if (defaultScheme == null || defaultScheme.isBlank()) {
        throw new IllegalArgumentException("Endpoint URI needs a scheme: " + value);
      }
      value = defaultScheme + SCHEME_SEPARATOR + value;
    }
    value = QUERY_OR_FRAGMENT.matcher(USER_INFO.matcher(value).replaceFirst("$1")).replaceFirst("");

    try {
      var parsed = new URI(value);
      var authority = parsed.getRawAuthority();
      if (parsed.getScheme() == null || authority == null || authority.isBlank()) {
        return value;
      }

      String host;
      int port;
      if (parsed.getHost() != null) {
        host = parsed.getHost();
        port = parsed.getPort();
      } else {
        // e.g. host names with underscores, which java.net.URI does not accept as host
        var separator = authority.lastIndexOf(':');
        var portPart = separator > 0 ? authority.substring(separator + 1) : "";
        if (!portPart.isEmpty() && portPart.chars().allMatch(Character::isDigit)) {
          host = authority.substring(0, separator);
          port = Integer.parseInt(portPart);
        } else {
          host = authority;
          port = -1;
        }
      }
      if (port < 0) {
        port = defaultPort;
      }

      return parsed.getScheme().toLowerCase(Locale.ROOT)
          + SCHEME_SEPARATOR
          + host.toLowerCase(Locale.ROOT)
          + (port >= 0 ? ":" + port : "")
          + stripTrailingSlashes(parsed.getRawPath());
    } catch (URISyntaxException e) {
      return value;
    }
  }

  /**
   * A host and port that are configured as separate settings, in endpoint form. A host that is typed
   * with its own scheme or port keeps them.
   *
   * @param scheme      scheme of the connection, e.g. {@code jdbc:sqlserver} is written as {@code sqlserver}
   * @param host        configured host
   * @param port        configured port, or null to use the default port
   * @param defaultPort port to use when neither the host nor the port setting has one, or -1 for none
   * @return the endpoint URI, or null for a blank host
   */
  public static String ofHostAndPort(String scheme, String host, Integer port, int defaultPort) {
    if (host == null || host.isBlank()) {
      return null;
    }
    return of(host, scheme, port != null && port > 0 ? port : defaultPort);
  }

  /**
   * @return the lowercase scheme of the URI, or null if it has none
   */
  public static String scheme(String uri) {
    if (uri == null) {
      return null;
    }
    var separator = uri.indexOf(SCHEME_SEPARATOR);
    return separator > 0 ? uri.substring(0, separator).trim().toLowerCase(Locale.ROOT) : null;
  }

  private static String stripTrailingSlashes(String path) {
    if (path == null) {
      return "";
    }
    var end = path.length();
    while (end > 0 && path.charAt(end - 1) == '/') {
      end--;
    }
    return path.substring(0, end);
  }
}
