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

package org.apache.streampipes.extensions.connectors.nats.shared;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * The NATS servers an adapter subscribes to or a sink publishes to, one endpoint per configured
 * server URL. Reads no secrets: the password is not needed to describe the connection.
 */
public final class NatsEndpointResolver {

  public static final String PROTOCOL = "NATS";
  public static final String DEFAULT_SCHEME = "nats";
  public static final int DEFAULT_PORT = 4222;

  public static final String ATTR_SUBJECT = EndpointAttributes.SUBJECT;
  public static final String ATTR_AUTHENTICATION = EndpointAttributes.AUTHENTICATION;
  public static final String ATTR_TLS = EndpointAttributes.TLS;

  /** Schemes the NATS client connects to with TLS. */
  private static final Set<String> TLS_SCHEMES = Set.of("tls", "nats+tls", "opentls");

  private NatsEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveAdapter(IParameterExtractor extractor) {
    return resolve(extractor, ExternalEndpoint::inbound);
  }

  public static List<ExternalEndpoint> resolveSink(IParameterExtractor extractor) {
    return resolve(extractor, ExternalEndpoint::outbound);
  }

  private static List<ExternalEndpoint> resolve(IParameterExtractor extractor,
                                                BiFunction<String, String, ExternalEndpoint> endpoint) {
    var subject = extractor.singleValueParameter(NatsConfigUtils.SUBJECT_KEY, String.class);
    var authentication = authenticationMethod(extractor.selectedAlternativeInternalId(NatsConfigUtils.ACCESS_MODE));
    return serverUris(extractor.singleValueParameter(NatsConfigUtils.URLS_KEY, String.class)).stream()
        .map(uri -> endpoint.apply(uri, PROTOCOL)
            .withAttribute(ATTR_SUBJECT, "Subject", subject)
            .withAttribute(ATTR_AUTHENTICATION, "Authentication", authentication)
            .withAttribute(ATTR_TLS, "TLS", String.valueOf(TLS_SCHEMES.contains(EndpointUris.scheme(uri)))))
        .toList();
  }

  /**
   * The server URLs split like the connection does it, as {@code nats://host:port} unless they name
   * another scheme, without credentials.
   */
  static List<String> serverUris(String urls) {
    if (urls == null || urls.isBlank()) {
      return List.of();
    }
    return Arrays.stream(urls.split(","))
        .map(String::trim)
        .filter(url -> !url.isEmpty())
        .map(url -> EndpointUris.of(url, DEFAULT_SCHEME, DEFAULT_PORT))
        .distinct()
        .toList();
  }

  static String authenticationMethod(String selectedAlternative) {
    if (NatsConfigUtils.USERNAME_ACCESS.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_USERNAME_PASSWORD;
    } else if (NatsConfigUtils.ANONYMOUS_ACCESS.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_ANONYMOUS;
    }
    return selectedAlternative;
  }
}
