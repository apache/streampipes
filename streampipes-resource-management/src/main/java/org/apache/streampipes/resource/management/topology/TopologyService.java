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

import org.apache.streampipes.model.assets.SpAssetModel;
import org.apache.streampipes.model.topology.ImpactItem;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyGraph;
import org.apache.streampipes.model.topology.TopologyLayer;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Builds the topology from all contributors and answers graph and impact queries.
 *
 * <p>Building reads every contributor's resources, so the assembled graph is kept as a snapshot for
 * {@link #DEFAULT_MAX_AGE} and shared by graph and impact queries. Not every resource announces its
 * changes (charts, dashboards, assets and contributed resources do not), so the snapshot expires instead
 * of being kept until it is invalidated. {@link #invalidate()} drops it earlier, e.g. after an adapter
 * was saved or endpoints were resolved, and when a caller asks for the current state.</p>
 */
public class TopologyService {

  public static final Duration DEFAULT_MAX_AGE = Duration.ofSeconds(30);

  private static final Logger LOG = LoggerFactory.getLogger(TopologyService.class);

  private final List<TopologyContributor> contributors;
  private final Supplier<List<SpAssetModel>> assets;
  private final Duration maxAge;
  private final Clock clock;

  private final Object buildLock = new Object();
  private final AtomicLong generation = new AtomicLong();
  private volatile Snapshot snapshot;

  public TopologyService(List<TopologyContributor> contributors, Supplier<List<SpAssetModel>> assets) {
    this(contributors, assets, DEFAULT_MAX_AGE, Clock.systemUTC());
  }

  public TopologyService(List<TopologyContributor> contributors,
                         Supplier<List<SpAssetModel>> assets,
                         Duration maxAge,
                         Clock clock) {
    this.contributors = contributors;
    this.assets = assets;
    this.maxAge = maxAge;
    this.clock = clock;
  }

  /**
   * Drops the snapshot, so the next query builds the graph from the stored resources.
   */
  public void invalidate() {
    generation.incrementAndGet();
    snapshot = null;
  }

  public TopologyGraph graph(TopologyQuery query) {
    var full = current();
    var nodes = new LinkedHashMap<String, TopologyNode>();
    full.nodes().values().stream()
        .filter(node -> query.assetId() == null || node.assetIds().contains(query.assetId()))
        .forEach(node -> nodes.put(node.id(), node));
    if (query.assetId() != null) {
      addAdjacentDerivedNodes(full, nodes);
    }
    if (query.types() != null && !query.types().isEmpty()) {
      nodes.values().removeIf(node -> !query.types().contains(node.type()));
    }

    var edges = full.edges().stream()
        .filter(edge -> nodes.containsKey(edge.source()) && nodes.containsKey(edge.target()))
        .toList();

    List<TopologyNode> resultNodes;
    List<TopologyEdge> resultEdges;
    if (query.focusNodeId() != null) {
      if (!nodes.containsKey(query.focusNodeId())) {
        throw new NoSuchElementException("Unknown topology node " + query.focusNodeId());
      }
      var trace = trace(query.focusNodeId(), edges, query.direction(), query.depth());
      resultNodes = trace.reached().stream().map(nodes::get).toList();
      resultEdges = trace.edges();
    } else {
      resultNodes = new ArrayList<>(nodes.values());
      resultNodes.sort(Comparator.comparingInt(node -> layerOrder(full, node)));
      resultEdges = edges;
    }

    var truncated = resultNodes.size() > query.maxNodes();
    if (truncated) {
      resultNodes = resultNodes.subList(0, query.maxNodes());
      var kept = resultNodes.stream().map(TopologyNode::id).collect(Collectors.toSet());
      resultEdges = resultEdges.stream()
          .filter(edge -> kept.contains(edge.source()) && kept.contains(edge.target()))
          .toList();
    }
    return new TopologyGraph(new ArrayList<>(full.nodeTypes().values()), resultNodes, resultEdges, truncated);
  }

  /**
   * Lists everything reachable from a node, with the number of hops and the path.
   *
   * @param direction {@link TopologyDirection#UP} or {@link TopologyDirection#DOWN}
   * @param depth     maximum number of hops, 0 for unlimited
   */
  public List<ImpactItem> impact(String nodeId, TopologyDirection direction, int depth) {
    if (direction == TopologyDirection.BOTH) {
      throw new IllegalArgumentException("Impact needs direction up or down");
    }
    var full = current();
    if (!full.nodes().containsKey(nodeId)) {
      throw new NoSuchElementException("Unknown topology node " + nodeId);
    }
    var adjacency = adjacency(full.edges(), direction == TopologyDirection.DOWN);
    var dist = new LinkedHashMap<String, Integer>();
    var parent = new HashMap<String, String>();
    bfs(nodeId, adjacency, depth, dist, parent);

    return dist.entrySet().stream()
        .filter(entry -> !entry.getKey().equals(nodeId))
        .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
            .thenComparingInt(entry -> layerOrder(full, full.nodes().get(entry.getKey()))))
        .map(entry -> new ImpactItem(full.nodes().get(entry.getKey()), entry.getValue(),
            path(entry.getKey(), nodeId, parent)))
        .toList();
  }

  /**
   * The snapshot if it is younger than the maximum age, otherwise a newly built graph. Concurrent
   * callers wait for one build instead of building in parallel. A build that overlapped with
   * {@link #invalidate()} is returned to its caller but not kept, since it may miss the change.
   */
  private FullGraph current() {
    var current = snapshot;
    if (isFresh(current)) {
      return current.graph();
    }
    synchronized (buildLock) {
      current = snapshot;
      if (isFresh(current)) {
        return current.graph();
      }
      var startedGeneration = generation.get();
      var graph = build();
      if (generation.get() == startedGeneration) {
        snapshot = new Snapshot(graph, clock.instant());
      }
      return graph;
    }
  }

  private boolean isFresh(Snapshot current) {
    return current != null && current.builtAt().plus(maxAge).isAfter(clock.instant());
  }

  private FullGraph build() {
    var nodeTypes = new LinkedHashMap<String, TopologyNodeType>();
    var nodes = new LinkedHashMap<String, TopologyNode>();
    var edges = new LinkedHashSet<TopologyEdge>();
    var streams = new ArrayList<TopologyStreamLink>();
    var assetIndex = new AssetIndex(assets.get());

    for (var contributor : contributors) {
      try {
        contributor.nodeTypes().forEach(type -> nodeTypes.putIfAbsent(type.id(), type));
        var contribution = contributor.contribute();
        contribution.nodes().forEach(node -> nodes.putIfAbsent(node.id(), node));
        edges.addAll(contribution.edges());
        if (contribution.streams() != null) {
          streams.addAll(contribution.streams());
        }
      } catch (RuntimeException e) {
        LOG.warn("Topology contributor {} failed", contributor.getClass().getName(), e);
      }
    }
    edges.addAll(streamEdges(streams));

    nodes.replaceAll((id, node) -> node.withAssetIds(assetIds(node, assetIndex)));

    var validEdges = edges.stream()
        .filter(edge -> {
          var valid = nodes.containsKey(edge.source()) && nodes.containsKey(edge.target());
          if (!valid) {
            LOG.debug("Dropping topology edge to unknown node: {} -> {}", edge.source(), edge.target());
          }
          return valid;
        })
        .toList();
    // Shared by all queries until the snapshot expires, so it must not change.
    return new FullGraph(Collections.unmodifiableMap(nodeTypes), Collections.unmodifiableMap(nodes), validEdges);
  }

  /**
   * The assets a node belongs to: those its contributor states, e.g. for a resource that is part of
   * an asset model without being linked to it, plus those the resource is linked to.
   */
  private static List<String> assetIds(TopologyNode node, AssetIndex assetIndex) {
    var assetIds = new LinkedHashSet<String>();
    if (node.assetIds() != null) {
      assetIds.addAll(node.assetIds());
    }
    assetIds.addAll(assetIndex.assetIdsOf(node.elementId()));
    return List.copyOf(assetIds);
  }

  /**
   * Connects every producer of a stream to every consumer of it. A node never feeds itself.
   */
  static List<TopologyEdge> streamEdges(List<TopologyStreamLink> streams) {
    var producers = new HashMap<String, List<String>>();
    streams.stream()
        .filter(link -> link.role() == TopologyStreamLink.Role.PRODUCES)
        .forEach(link -> producers.computeIfAbsent(link.streamId(), key -> new ArrayList<>()).add(link.nodeId()));
    return streams.stream()
        .filter(link -> link.role() == TopologyStreamLink.Role.CONSUMES)
        .flatMap(link -> producers.getOrDefault(link.streamId(), List.of()).stream()
            .filter(producer -> !producer.equals(link.nodeId()))
            .map(producer -> TopologyEdge.of(producer, link.nodeId(), CoreTopologyTypes.FEEDS)))
        .distinct()
        .toList();
  }

  private void addAdjacentDerivedNodes(FullGraph full, Map<String, TopologyNode> nodes) {
    var kept = new HashSet<>(nodes.keySet());
    for (var edge : full.edges()) {
      if (kept.contains(edge.source())) {
        addIfDerived(full.nodes().get(edge.target()), nodes);
      }
      if (kept.contains(edge.target())) {
        addIfDerived(full.nodes().get(edge.source()), nodes);
      }
    }
  }

  private void addIfDerived(TopologyNode node, Map<String, TopologyNode> nodes) {
    if (node != null && node.elementId() == null) {
      nodes.putIfAbsent(node.id(), node);
    }
  }

  private Trace trace(String focus, List<TopologyEdge> edges, TopologyDirection direction, int depth) {
    var reached = new LinkedHashSet<String>();
    reached.add(focus);
    var traceEdges = new ArrayList<TopologyEdge>();

    if (direction != TopologyDirection.UP) {
      var dist = new LinkedHashMap<String, Integer>();
      bfs(focus, adjacency(edges, true), depth, dist, new HashMap<>());
      reached.addAll(dist.keySet());
      edges.stream()
          .filter(edge -> dist.containsKey(edge.source()) && dist.containsKey(edge.target())
              && dist.get(edge.target()) == dist.get(edge.source()) + 1)
          .forEach(traceEdges::add);
    }
    if (direction != TopologyDirection.DOWN) {
      var dist = new LinkedHashMap<String, Integer>();
      bfs(focus, adjacency(edges, false), depth, dist, new HashMap<>());
      reached.addAll(dist.keySet());
      edges.stream()
          .filter(edge -> dist.containsKey(edge.source()) && dist.containsKey(edge.target())
              && dist.get(edge.source()) == dist.get(edge.target()) + 1)
          .filter(edge -> !traceEdges.contains(edge))
          .forEach(traceEdges::add);
    }
    return new Trace(new ArrayList<>(reached), traceEdges);
  }

  private static Map<String, List<String>> adjacency(List<TopologyEdge> edges, boolean downstream) {
    var adjacency = new HashMap<String, List<String>>();
    for (var edge : edges) {
      var from = downstream ? edge.source() : edge.target();
      var to = downstream ? edge.target() : edge.source();
      adjacency.computeIfAbsent(from, key -> new ArrayList<>()).add(to);
    }
    return adjacency;
  }

  private static void bfs(String start,
                          Map<String, List<String>> adjacency,
                          int depth,
                          Map<String, Integer> dist,
                          Map<String, String> parent) {
    dist.put(start, 0);
    var queue = new ArrayDeque<String>();
    queue.add(start);
    while (!queue.isEmpty()) {
      var current = queue.poll();
      var currentDepth = dist.get(current);
      if (depth > 0 && currentDepth >= depth) {
        continue;
      }
      for (var next : adjacency.getOrDefault(current, List.of())) {
        if (!dist.containsKey(next)) {
          dist.put(next, currentDepth + 1);
          parent.put(next, current);
          queue.add(next);
        }
      }
    }
  }

  private static List<String> path(String nodeId, String origin, Map<String, String> parent) {
    var path = new ArrayList<String>();
    var current = parent.get(nodeId);
    while (current != null && !current.equals(origin)) {
      path.addFirst(current);
      current = parent.get(current);
    }
    return path;
  }

  private static int layerOrder(FullGraph full, TopologyNode node) {
    var type = node != null ? full.nodeTypes().get(node.type()) : null;
    return type != null && type.layer() != null ? type.layer().ordinal() : TopologyLayer.values().length;
  }

  private record Snapshot(FullGraph graph, Instant builtAt) {
  }

  private record FullGraph(Map<String, TopologyNodeType> nodeTypes,
                           Map<String, TopologyNode> nodes,
                           List<TopologyEdge> edges) {
  }

  private record Trace(List<String> reached, List<TopologyEdge> edges) {
  }
}
