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

package org.apache.streampipes.extensions.connectors.influx.shared;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;
import java.util.function.BiFunction;

import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_AUTHENTICATION;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_HOST_KEY;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_MEASUREMENT_KEY;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_NAME_KEY;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_PORT_KEY;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_PROTOCOL;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.DATABASE_TOKEN_ALT;
import static org.apache.streampipes.extensions.connectors.influx.shared.InfluxKeys.USERNAME_PASSWORD_ALT;

/**
 * The InfluxDB server an adapter reads from or a sink writes to, as {@code http(s)://host:port};
 * database and measurement are attributes. Reads no secrets: neither token nor password is needed
 * to describe the connection.
 */
public final class InfluxEndpointResolver {

  public static final String PROTOCOL = "InfluxDB";
  public static final String DEFAULT_SCHEME = "http";
  public static final int DEFAULT_PORT = 8086;

  public static final String ATTR_DATABASE = "database";
  public static final String ATTR_MEASUREMENT = "measurement";
  public static final String ATTR_AUTHENTICATION = EndpointAttributes.AUTHENTICATION;
  public static final String ATTR_TLS = EndpointAttributes.TLS;

  private InfluxEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveAdapter(IParameterExtractor extractor) {
    return resolve(extractor, ExternalEndpoint::inbound);
  }

  public static List<ExternalEndpoint> resolveSink(IParameterExtractor extractor) {
    return resolve(extractor, ExternalEndpoint::outbound);
  }

  private static List<ExternalEndpoint> resolve(IParameterExtractor extractor,
                                                BiFunction<String, String, ExternalEndpoint> endpoint) {
    var scheme = extractor.selectedSingleValueInternalName(DATABASE_PROTOCOL, String.class);
    if (scheme == null || scheme.isBlank()) {
      scheme = DEFAULT_SCHEME;
    }
    var uri = EndpointUris.ofHostAndPort(scheme,
        extractor.singleValueParameter(DATABASE_HOST_KEY, String.class),
        extractor.singleValueParameter(DATABASE_PORT_KEY, Integer.class),
        DEFAULT_PORT);
    return List.of(endpoint.apply(uri, PROTOCOL)
        .withAttribute(ATTR_DATABASE, "Database", extractor.singleValueParameter(DATABASE_NAME_KEY, String.class))
        .withAttribute(ATTR_MEASUREMENT, "Measurement",
            extractor.singleValueParameter(DATABASE_MEASUREMENT_KEY, String.class))
        .withAttribute(ATTR_AUTHENTICATION, "Authentication",
            authenticationMethod(extractor.selectedAlternativeInternalId(DATABASE_AUTHENTICATION)))
        .withAttribute(ATTR_TLS, "TLS", String.valueOf("https".equals(EndpointUris.scheme(uri)))));
  }

  static String authenticationMethod(String selectedAlternative) {
    if (DATABASE_TOKEN_ALT.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_TOKEN;
    } else if (USERNAME_PASSWORD_ALT.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_USERNAME_PASSWORD;
    }
    return selectedAlternative;
  }
}
