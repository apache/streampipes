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
package org.apache.streampipes.resource.management.topology;

import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyLayer;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The complete topology with the edges of every node, for queries and finding rules.
 *
 * <p>Built once per snapshot and shared by all callers, so it never changes: maps and lists are copies
 * that cannot be modified. Nodes and edges are records; the endpoint attributes of edges must not be
 * changed either.</p>
 */
public final class TopologyGraphIndex {

  private final Map<String, TopologyNodeType> nodeTypes;
  private final Map<String, TopologyNode> nodes;
  private final List<TopologyEdge> edges;
  private final Map<String, List<TopologyEdge>> incoming;
  private final Map<String, List<TopologyEdge>> outgoing;

  /**
   * @param nodeTypes node types by id, in contribution order
   * @param nodes     nodes by id, in contribution order
   * @param edges     edges between known nodes
   */
  public TopologyGraphIndex(Map<String, TopologyNodeType> nodeTypes,
                            Map<String, TopologyNode> nodes,
                            List<TopologyEdge> edges) {
    this.nodeTypes = Collections.unmodifiableMap(new LinkedHashMap<>(nodeTypes));
    this.nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
    this.edges = List.copyOf(edges);
    var incomingLists = new HashMap<String, List<TopologyEdge>>();
    var outgoingLists = new HashMap<String, List<TopologyEdge>>();
    for (var edge : this.edges) {
      outgoingLists.computeIfAbsent(edge.source(), key -> new ArrayList<>()).add(edge);
      incomingLists.computeIfAbsent(edge.target(), key -> new ArrayList<>()).add(edge);
    }
    this.incoming = freeze(incomingLists);
    this.outgoing = freeze(outgoingLists);
  }

  private static Map<String, List<TopologyEdge>> freeze(Map<String, List<TopologyEdge>> lists) {
    var frozen = new HashMap<String, List<TopologyEdge>>();
    lists.forEach((nodeId, list) -> frozen.put(nodeId, List.copyOf(list)));
    return Collections.unmodifiableMap(frozen);
  }

  public Map<String, TopologyNodeType> nodeTypes() {
    return nodeTypes;
  }

  public Map<String, TopologyNode> nodesById() {
    return nodes;
  }

  public Collection<TopologyNode> nodes() {
    return nodes.values();
  }

  public List<TopologyNode> nodesOfType(String typeId) {
    return nodes.values().stream().filter(node -> typeId.equals(node.type())).toList();
  }

  public Optional<TopologyNode> node(String nodeId) {
    return Optional.ofNullable(nodes.get(nodeId));
  }

  public List<TopologyEdge> edges() {
    return edges;
  }

  /** Edges that end at the node, i.e. where its data comes from. */
  public List<TopologyEdge> incoming(String nodeId) {
    return incoming.getOrDefault(nodeId, List.of());
  }

  /** Edges that start at the node, i.e. where its data goes. */
  public List<TopologyEdge> outgoing(String nodeId) {
    return outgoing.getOrDefault(nodeId, List.of());
  }

  /** The nodes one hop upstream. */
  public List<TopologyNode> sources(String nodeId) {
    return incoming(nodeId).stream().map(edge -> nodes.get(edge.source())).distinct().toList();
  }

  /** The nodes one hop downstream. */
  public List<TopologyNode> targets(String nodeId) {
    return outgoing(nodeId).stream().map(edge -> nodes.get(edge.target())).distinct().toList();
  }

  /** The column of a node, or null if its type is unknown or has none. */
  public TopologyLayer layer(TopologyNode node) {
    var type = node != null ? nodeTypes.get(node.type()) : null;
    return type != null ? type.layer() : null;
  }
}
