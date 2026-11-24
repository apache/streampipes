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

  public static final String ATTR_SECURITY_MODE = "securityMode";
  public static final String ATTR_SECURITY_POLICY = "securityPolicy";
  public static final String ATTR_AUTHENTICATION = "authentication";
  public static final String ATTR_NODE_COUNT = "nodeCount";
  public static final String ATTR_READ_MODE = "readMode";
  public static final String ATTR_PULL_INTERVAL = "pullIntervalMs";
  public static final String ATTR_TARGET_NODE = "targetNode";

  private OpcUaEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveAdapter(IStaticPropertyExtractor extractor) {
    var endpoint = withConnectionAttributes(ExternalEndpoint.inbound(
        SpOpcUaConfigExtractor.extractServerUrl(extractor), PROTOCOL), extractor);

    endpoint.withAttribute(ATTR_NODE_COUNT, "Nodes", String.valueOf(selectedNodes(extractor).size()));

    if (PULL_MODE.name().equals(extractor.selectedAlternativeInternalId(ADAPTER_TYPE.name()))) {
      endpoint.withAttribute(ATTR_READ_MODE, "Read mode", "Pull");
      var interval = extractor.singleValueParameter(PULLING_INTERVAL.name(), Integer.class);
      endpoint.withAttribute(ATTR_PULL_INTERVAL, "Pull interval (ms)", interval != null ? interval.toString() : null);
    } else {
      endpoint.withAttribute(ATTR_READ_MODE, "Read mode", "Subscription");
    }

    return List.of(endpoint);
  }

  public static List<ExternalEndpoint> resolveAlarmAdapter(IStaticPropertyExtractor extractor) {
    return List.of(withConnectionAttributes(ExternalEndpoint.inbound(
        SpOpcUaConfigExtractor.extractServerUrl(extractor), PROTOCOL), extractor));
  }

  public static List<ExternalEndpoint> resolveSink(IStaticPropertyExtractor extractor) {
    var endpoint = withConnectionAttributes(ExternalEndpoint.outbound(
        SpOpcUaConfigExtractor.extractServerUrl(extractor), PROTOCOL), extractor);

    var nodes = selectedNodes(extractor);
    endpoint.withAttribute(ATTR_TARGET_NODE, "Target node", nodes.isEmpty() ? null : nodes.get(0));

    return List.of(endpoint);
  }

  static String authenticationMethod(String selectedAlternative) {
    if (SharedUserConfiguration.USER_AUTHENTICATION_ANONYMOUS.equals(selectedAlternative)) {
      return "Anonymous";
    } else if (USERNAME_GROUP.name().equals(selectedAlternative)) {
      return "Username and password";
    } else if (SharedUserConfiguration.X509_GROUP.equals(selectedAlternative)) {
      return "X.509 certificate";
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
