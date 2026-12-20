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

package org.apache.streampipes.extensions.connectors.kafka.shared.kafka;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.apache.kafka.common.security.auth.SecurityProtocol;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.ACCESS_MODE;
import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.ADDITIONAL_PROPERTIES;
import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.BOOTSTRAP_SERVERS_KEY;
import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.SASL_PLAIN;
import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.SASL_SSL;
import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.SECURITY_MECHANISM;
import static org.apache.streampipes.extensions.connectors.kafka.shared.kafka.KafkaConfigProvider.TOPIC_KEY;

/**
 * The Kafka brokers an adapter reads from or a sink writes to, one endpoint per configured
 * bootstrap server, so that adapters and sinks sharing a broker meet at the same endpoint.
 * Reads no secrets: the SASL password is not needed to describe the connection.
 */
public final class KafkaEndpointResolver {

  public static final String PROTOCOL = "Kafka";
  public static final String SCHEME = "kafka";
  public static final int DEFAULT_PORT = 9092;

  public static final String ATTR_TOPIC = EndpointAttributes.TOPIC;
  public static final String ATTR_AUTHENTICATION = EndpointAttributes.AUTHENTICATION;
  public static final String ATTR_TLS = EndpointAttributes.TLS;
  public static final String ATTR_SASL_MECHANISM = "saslMechanism";

  private static final String SECURITY_PROTOCOL_PROPERTY = "security.protocol";

  private KafkaEndpointResolver() {
  }

  /** The adapter's topic is a selection loaded from the broker. */
  public static List<ExternalEndpoint> resolveAdapter(IParameterExtractor extractor) {
    return resolve(extractor, extractor.selectedSingleValue(TOPIC_KEY, String.class), ExternalEndpoint::inbound);
  }

  /** The sink's topic is typed in. */
  public static List<ExternalEndpoint> resolveSink(IParameterExtractor extractor) {
    return resolve(extractor, extractor.singleValueParameter(TOPIC_KEY, String.class), ExternalEndpoint::outbound);
  }

  private static List<ExternalEndpoint> resolve(IParameterExtractor extractor,
                                                String topic,
                                                BiFunction<String, String, ExternalEndpoint> endpoint) {
    var securityProtocol = securityProtocol(extractor);
    var sasl = securityProtocol == SecurityProtocol.SASL_PLAINTEXT || securityProtocol == SecurityProtocol.SASL_SSL;
    var tls = securityProtocol == SecurityProtocol.SSL || securityProtocol == SecurityProtocol.SASL_SSL;
    // The mechanism is part of the selected SASL option; SASL set only through additional
    // properties has no mechanism selection to report.
    var selectedAccess = extractor.selectedAlternativeInternalId(ACCESS_MODE);
    var mechanism = SASL_PLAIN.equals(selectedAccess) || SASL_SSL.equals(selectedAccess)
        ? extractor.selectedSingleValue(SECURITY_MECHANISM, String.class)
        : null;

    return brokerUris(extractor.singleValueParameter(BOOTSTRAP_SERVERS_KEY, String.class)).stream()
        .map(uri -> endpoint.apply(uri, PROTOCOL)
            .withAttribute(ATTR_TOPIC, "Topic", topic)
            .withAttribute(ATTR_AUTHENTICATION, "Authentication",
                sasl ? EndpointAttributes.AUTH_USERNAME_PASSWORD : EndpointAttributes.AUTH_ANONYMOUS)
            .withAttribute(ATTR_SASL_MECHANISM, "SASL mechanism", mechanism)
            .withAttribute(ATTR_TLS, "TLS", String.valueOf(tls)))
        .toList();
  }

  /**
   * The brokers as {@code kafka://host:port}, validated like the connection does it.
   */
  static List<String> brokerUris(String bootstrapServers) {
    return Arrays.stream(KafkaBootstrapServersParser.parse(bootstrapServers).split(","))
        .map(broker -> EndpointUris.of(broker, SCHEME, DEFAULT_PORT))
        .distinct()
        .toList();
  }

  /**
   * The selected access mode, unless the additional properties set {@code security.protocol},
   * which then wins like it does for the client.
   */
  static SecurityProtocol securityProtocol(IParameterExtractor extractor) {
    var override = KafkaConfigExtractor
        .parseAdditionalProperties(extractor.codeblockValue(ADDITIONAL_PROPERTIES))
        .get(SECURITY_PROTOCOL_PROPERTY);
    if (override != null) {
      try {
        return SecurityProtocol.forName(override.trim());
      } catch (IllegalArgumentException e) {
        // an invalid value fails the connection as well; report the selected mode
      }
    }
    return new KafkaConfigExtractor().getSecurityProtocol(extractor.selectedAlternativeInternalId(ACCESS_MODE));
  }
}
