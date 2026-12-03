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

package org.apache.streampipes.extensions.connectors.mqtt.shared;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;

/**
 * Describes the MQTT broker an adapter or sink connects to, for the topology view.
 *
 * <p>Works on the configuration only and never reads secrets.</p>
 */
public final class MqttEndpointResolver {

  public static final String PROTOCOL = "MQTT";
  public static final String DEFAULT_SCHEME = "tcp";
  public static final int DEFAULT_PORT = 1883;
  public static final int DEFAULT_TLS_PORT = 8883;

  public static final String ATTR_TOPIC = EndpointAttributes.TOPIC;
  public static final String ATTR_QOS = "qos";
  public static final String ATTR_AUTHENTICATION = EndpointAttributes.AUTHENTICATION;
  public static final String ATTR_TLS = EndpointAttributes.TLS;

  private MqttEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveAdapter(IParameterExtractor extractor) {
    return List.of(withSharedAttributes(ExternalEndpoint.inbound(brokerUrl(extractor), PROTOCOL), extractor));
  }

  public static List<ExternalEndpoint> resolveSink(IParameterExtractor extractor) {
    var endpoint = withSharedAttributes(ExternalEndpoint.outbound(brokerUrl(extractor), PROTOCOL), extractor);
    var qos = extractor.selectedSingleValue(MqttConnectUtils.QOS_LEVEL_KEY, String.class);
    endpoint.withAttribute(ATTR_QOS, "QoS", qos != null ? qos.replaceAll("\\D+", "") : null);
    return List.of(endpoint);
  }

  static String authenticationMethod(String selectedAlternative) {
    if (MqttConnectUtils.ANONYMOUS_ACCESS.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_ANONYMOUS;
    } else if (MqttConnectUtils.USERNAME_ACCESS.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_USERNAME_PASSWORD;
    } else if (MqttConnectUtils.CLIENT_CERT_ACCESS.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_CERTIFICATE;
    }
    return selectedAlternative;
  }

  /**
   * The broker URL as endpoint URI: default port by scheme (1883, or 8883 for TLS schemes),
   * lowercase host, and without the user info that broker URLs may contain.
   */
  static String brokerUrl(IParameterExtractor extractor) {
    var brokerUrl = extractor.singleValueParameter(MqttConnectUtils.BROKER_URL, String.class);
    var scheme = EndpointUris.scheme(brokerUrl);
    var defaultPort = MqttConnectUtils.tlsEnabled(scheme) ? DEFAULT_TLS_PORT : DEFAULT_PORT;
    return EndpointUris.of(brokerUrl, DEFAULT_SCHEME, defaultPort);
  }

  private static ExternalEndpoint withSharedAttributes(ExternalEndpoint endpoint,
                                                       IParameterExtractor extractor) {
    var selectedAccess = extractor.selectedAlternativeInternalId(MqttConnectUtils.ACCESS_MODE);
    var tls = MqttConnectUtils.CLIENT_CERT_ACCESS.equals(selectedAccess)
        || MqttConnectUtils.tlsEnabled(EndpointUris.scheme(endpoint.getUri()));

    return endpoint
        .withAttribute(ATTR_TOPIC, "Topic", extractor.singleValueParameter(MqttConnectUtils.TOPIC, String.class))
        .withAttribute(ATTR_AUTHENTICATION, "Authentication", authenticationMethod(selectedAccess))
        .withAttribute(ATTR_TLS, "TLS", String.valueOf(tls));
  }
}
