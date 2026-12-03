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

package org.apache.streampipes.extensions.connectors.pulsar;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.extensions.connectors.pulsar.adapter.PulsarProtocol;
import org.apache.streampipes.extensions.connectors.pulsar.sink.PulsarPublisherSink;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;

/**
 * The Pulsar broker an adapter subscribes to or a sink publishes to. The connection has neither
 * authentication nor TLS settings and always uses {@code pulsar://}.
 */
public final class PulsarEndpointResolver {

  public static final String PROTOCOL = "Pulsar";
  public static final String SCHEME = "pulsar";
  public static final int DEFAULT_PORT = 6650;

  public static final String ATTR_TOPIC = EndpointAttributes.TOPIC;
  public static final String ATTR_SUBSCRIPTION = "subscription";

  private PulsarEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveAdapter(IParameterExtractor extractor) {
    var uri = EndpointUris.ofHostAndPort(SCHEME,
        extractor.singleValueParameter(PulsarProtocol.PULSAR_BROKER_HOST, String.class),
        extractor.singleValueParameter(PulsarProtocol.PULSAR_BROKER_PORT, Integer.class),
        DEFAULT_PORT);
    return List.of(ExternalEndpoint.inbound(uri, PROTOCOL)
        .withAttribute(ATTR_TOPIC, "Topic", extractor.singleValueParameter(PulsarProtocol.PULSAR_TOPIC, String.class))
        .withAttribute(ATTR_SUBSCRIPTION, "Subscription",
            extractor.singleValueParameter(PulsarProtocol.PULSAR_SUBSCRIPTION_NAME, String.class)));
  }

  public static List<ExternalEndpoint> resolveSink(IParameterExtractor extractor) {
    var uri = EndpointUris.ofHostAndPort(SCHEME,
        extractor.singleValueParameter(PulsarPublisherSink.PULSAR_HOST_KEY, String.class),
        extractor.singleValueParameter(PulsarPublisherSink.PULSAR_PORT_KEY, Integer.class),
        DEFAULT_PORT);
    return List.of(ExternalEndpoint.outbound(uri, PROTOCOL)
        .withAttribute(ATTR_TOPIC, "Topic",
            extractor.singleValueParameter(PulsarPublisherSink.TOPIC_KEY, String.class)));
  }
}
