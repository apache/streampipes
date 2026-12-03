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

package org.apache.streampipes.resource.management.topology.core;

import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.FEEDS;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.INBOUND_ENDPOINT;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.OUTBOUND_ENDPOINT;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.PIPELINE;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.PUBLISHES_TO;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * External endpoints from the stored endpoint resolution results. Inbound and outbound endpoints are
 * separate nodes, even for the same URI, so the graph keeps flowing in one direction.
 */
public class EndpointTopologyContributor implements TopologyContributor {

  private static final String PROTOCOL = "protocol";

  private final IEndpointResolutionStorage resolutionStorage;

  public EndpointTopologyContributor(IEndpointResolutionStorage resolutionStorage) {
    this.resolutionStorage = resolutionStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(INBOUND_ENDPOINT, OUTBOUND_ENDPOINT);
  }

  @Override
  public TopologyContribution contribute() {
    var nodes = new LinkedHashMap<String, TopologyNode>();
    var edges = new ArrayList<TopologyEdge>();
    for (var result : resolutionStorage.findAll()) {
      if (result.getEndpoints() == null || result.getResourceId() == null) {
        continue;
      }
      var resourceNodeId = result.getResourceType() == EndpointResolutionModelType.ADAPTER
          ? nodeId(ADAPTER, result.getResourceId())
          : nodeId(PIPELINE, result.getResourceId());

      for (var endpoint : result.getEndpoints()) {
        if (endpoint.getUri() == null) {
          continue;
        }
        var inbound = endpoint.getDirection() != EndpointDirection.OUTBOUND;
        var type = inbound ? INBOUND_ENDPOINT : OUTBOUND_ENDPOINT;
        var endpointNodeId = nodeId(type, endpoint.getUri());
        nodes.putIfAbsent(endpointNodeId, new TopologyNode(endpointNodeId, type.id(), null, endpoint.getUri(),
            TopologyNodeStatus.NONE, List.of(),
            endpoint.getProtocol() != null ? Map.of(PROTOCOL, endpoint.getProtocol()) : Map.of()));

        List<EndpointAttribute> attributes = endpoint.getAttributes() != null ? endpoint.getAttributes() : List.of();
        edges.add(inbound
            ? new TopologyEdge(endpointNodeId, resourceNodeId, FEEDS, attributes)
            : new TopologyEdge(resourceNodeId, endpointNodeId, PUBLISHES_TO, attributes));
      }
    }
    return new TopologyContribution(new ArrayList<>(nodes.values()), edges);
  }
}
