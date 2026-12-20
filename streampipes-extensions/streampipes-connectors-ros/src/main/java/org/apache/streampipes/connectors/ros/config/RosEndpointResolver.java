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

package org.apache.streampipes.connectors.ros.config;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;

import static org.apache.streampipes.connectors.ros.config.RosConfig.ROS_HOST_KEY;
import static org.apache.streampipes.connectors.ros.config.RosConfig.ROS_PORT_KEY;
import static org.apache.streampipes.connectors.ros.config.RosConfig.TOPIC_KEY;

/**
 * The rosbridge server an adapter subscribes to or a sink publishes to. rosbridge speaks
 * WebSocket ({@code ws://host:port}, 9090 by convention) without authentication or TLS settings.
 */
public final class RosEndpointResolver {

  public static final String PROTOCOL = "ROS";
  public static final String SCHEME = "ws";
  public static final int DEFAULT_PORT = 9090;

  public static final String ATTR_TOPIC = EndpointAttributes.TOPIC;

  private RosEndpointResolver() {
  }

  /** The adapter's topic is a selection loaded from the robot. */
  public static List<ExternalEndpoint> resolveAdapter(IParameterExtractor extractor) {
    return List.of(ExternalEndpoint.inbound(uri(extractor), PROTOCOL)
        .withAttribute(ATTR_TOPIC, "Topic", extractor.selectedSingleValue(TOPIC_KEY, String.class)));
  }

  /** The sink's topic is typed in. */
  public static List<ExternalEndpoint> resolveSink(IParameterExtractor extractor) {
    return List.of(ExternalEndpoint.outbound(uri(extractor), PROTOCOL)
        .withAttribute(ATTR_TOPIC, "Topic", extractor.singleValueParameter(TOPIC_KEY, String.class)));
  }

  static String uri(IParameterExtractor extractor) {
    return EndpointUris.ofHostAndPort(SCHEME,
        extractor.singleValueParameter(ROS_HOST_KEY, String.class),
        extractor.singleValueParameter(ROS_PORT_KEY, Integer.class),
        DEFAULT_PORT);
  }
}
