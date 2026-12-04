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

package org.apache.streampipes.extensions.connectors.opcua.config;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;

import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.ADAPTER_TYPE;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.AVAILABLE_NODES;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.PULLING_INTERVAL;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.PULL_MODE;
import static org.apache.streampipes.extensions.connectors.opcua.utils.OpcUaLabels.USERNAME_GROUP;

/**
 * Describes the OPC UA server an adapter or sink connects to, for the topology view.
 *
 * <p>Works on the configuration only and never reads secrets.</p>
 */
public final class OpcUaEndpointResolver {

  public static final String PROTOCOL = "OPC UA";
  public static final int DEFAULT_PORT = 4840;

  public static final String ATTR_SECURITY_MODE = "securityMode";
  public static final String ATTR_SECURITY_POLICY = "securityPolicy";
  public static final String ATTR_AUTHENTICATION = EndpointAttributes.AUTHENTICATION;
  public static final String ATTR_NODE_COUNT = "nodeCount";
  public static final String ATTR_READ_MODE = "readMode";
  public static final String ATTR_PULL_INTERVAL = "pullIntervalMs";
  public static final String ATTR_TARGET_NODE = "targetNode";

  public static final String READ_MODE_PULL = "PULL";
  public static final String READ_MODE_SUBSCRIPTION = "SUBSCRIPTION";

  private OpcUaEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveAdapter(IStaticPropertyExtractor extractor) {
    var endpoint = withConnectionAttributes(ExternalEndpoint.inbound(serverUri(extractor), PROTOCOL), extractor);

    endpoint.withAttribute(ATTR_NODE_COUNT, "Nodes", String.valueOf(selectedNodes(extractor).size()));

    if (PULL_MODE.name().equals(extractor.selectedAlternativeInternalId(ADAPTER_TYPE.name()))) {
      endpoint.withAttribute(ATTR_READ_MODE, "Read mode", READ_MODE_PULL);
      var interval = extractor.singleValueParameter(PULLING_INTERVAL.name(), Integer.class);
      endpoint.withAttribute(ATTR_PULL_INTERVAL, "Pull interval (ms)", interval != null ? interval.toString() : null);
    } else {
      endpoint.withAttribute(ATTR_READ_MODE, "Read mode", READ_MODE_SUBSCRIPTION);
    }

    return List.of(endpoint);
  }

  public static List<ExternalEndpoint> resolveAlarmAdapter(IStaticPropertyExtractor extractor) {
    return List.of(withConnectionAttributes(ExternalEndpoint.inbound(serverUri(extractor), PROTOCOL), extractor));
  }

  public static List<ExternalEndpoint> resolveSink(IStaticPropertyExtractor extractor) {
    var endpoint = withConnectionAttributes(ExternalEndpoint.outbound(serverUri(extractor), PROTOCOL), extractor);

    var nodes = selectedNodes(extractor);
    endpoint.withAttribute(ATTR_TARGET_NODE, "Target node", nodes.isEmpty() ? null : nodes.get(0));

    return List.of(endpoint);
  }

  /**
   * The server URL as endpoint URI: default port 4840, lowercase host, no credentials.
   */
  static String serverUri(IParameterExtractor extractor) {
    return EndpointUris.of(SpOpcUaConfigExtractor.extractServerUrl(extractor), DEFAULT_PORT);
  }

  static String authenticationMethod(String selectedAlternative) {
    if (SharedUserConfiguration.USER_AUTHENTICATION_ANONYMOUS.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_ANONYMOUS;
    } else if (USERNAME_GROUP.name().equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_USERNAME_PASSWORD;
    } else if (SharedUserConfiguration.X509_GROUP.equals(selectedAlternative)) {
      return EndpointAttributes.AUTH_CERTIFICATE;
    }
    return selectedAlternative;
  }

  private static ExternalEndpoint withConnectionAttributes(ExternalEndpoint endpoint,
                                                           IParameterExtractor extractor) {
    return endpoint
        .withAttribute(ATTR_SECURITY_MODE, "Security mode",
            extractor.selectedSingleValueInternalName(SharedUserConfiguration.SECURITY_MODE, String.class))
        .withAttribute(ATTR_SECURITY_POLICY, "Security policy",
            extractor.selectedSingleValue(SharedUserConfiguration.SECURITY_POLICY, String.class))
        .withAttribute(ATTR_AUTHENTICATION, "Authentication",
            authenticationMethod(
                extractor.selectedAlternativeInternalId(SharedUserConfiguration.USER_AUTHENTICATION)));
  }

  private static List<String> selectedNodes(IStaticPropertyExtractor extractor) {
    var nodes = extractor.selectedTreeNodesInternalNames(AVAILABLE_NODES.name(), String.class);
    return nodes != null ? nodes : List.of();
  }
}
