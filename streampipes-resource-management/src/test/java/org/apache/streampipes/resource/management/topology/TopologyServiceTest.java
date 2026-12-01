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

import org.apache.streampipes.model.assets.AssetLink;
import org.apache.streampipes.model.assets.SpAsset;
import org.apache.streampipes.model.assets.SpAssetModel;
import org.apache.streampipes.model.topology.ImpactItem;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyGraph;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.CHART;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DASHBOARD;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.INBOUND_ENDPOINT;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.OUTBOUND_ENDPOINT;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.PIPELINE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TopologyServiceTest {

  // opc --> a1 --> p1 --> d1 --> c1 --> b1
  //                 \--> mqtt-out
  // a2 --> p2 --> d2 --> c2 --> b1
  private static final TopologyNode OPC = derived(INBOUND_ENDPOINT, "opc.tcp://plc:4840");
  private static final TopologyNode MQTT_OUT = derived(OUTBOUND_ENDPOINT, "tcp://broker:1883");
  private static final TopologyNode A1 = node(ADAPTER, "a1");
  private static final TopologyNode A2 = node(ADAPTER, "a2");
  private static final TopologyNode P1 = node(PIPELINE, "p1");
  private static final TopologyNode P2 = node(PIPELINE, "p2");
  private static final TopologyNode D1 = node(DATASET, "d1");
  private static final TopologyNode D2 = node(DATASET, "d2");
  private static final TopologyNode C1 = node(CHART, "c1");
  private static final TopologyNode C2 = node(CHART, "c2");
  private static final TopologyNode B1 = node(DASHBOARD, "b1");

  private static final List<TopologyEdge> EDGES = List.of(
      edge(OPC, A1), edge(A1, P1), edge(P1, D1), edge(P1, MQTT_OUT), edge(D1, C1), edge(C1, B1),
      edge(A2, P2), edge(P2, D2), edge(D2, C2), edge(C2, B1),
      TopologyEdge.of(C1.id(), "chart:deleted", "shownIn")
  );

  private final TopologyService service = new TopologyService(
      List.of(contributor(List.of(OPC, MQTT_OUT, A1, A2, P1, P2, D1, D2, C1, C2, B1), EDGES)),
      () -> List.of(asset("plant", List.of("p2"), asset("line-2", List.of("a2", "d2"))))
  );

  @Test
  void shouldReturnLandscapeSortedByLayerWithoutEdgesToUnknownNodes() {
    var graph = service.graph(TopologyQuery.all());

    assertEquals(11, graph.nodes().size());
    assertEquals(10, graph.edges().size());
    assertEquals(OPC.id(), graph.nodes().get(0).id());
    assertEquals(B1.id(), graph.nodes().get(graph.nodes().size() - 1).id());
    assertEquals(7, graph.nodeTypes().size());
    assertFalse(graph.truncated());
  }

  @Test
  void shouldTraceDownstreamWithDepth() {
    var graph = service.graph(query(A1.id(), TopologyDirection.DOWN, 2, Set.of(), null));

    assertEquals(Set.of(A1.id(), P1.id(), D1.id(), MQTT_OUT.id()), ids(graph));
    assertEquals(3, graph.edges().size());
  }

  @Test
  void shouldTraceUpstreamAcrossBranches() {
    var graph = service.graph(query(B1.id(), TopologyDirection.UP, 0, Set.of(), null));

    assertEquals(Set.of(B1.id(), C1.id(), C2.id(), D1.id(), D2.id(), P1.id(), P2.id(), A1.id(), A2.id(), OPC.id()),
        ids(graph));
    assertFalse(ids(graph).contains(MQTT_OUT.id()));
  }

  @Test
  void shouldTraceBothDirectionsWithoutSideBranches() {
    var graph = service.graph(query(D1.id(), TopologyDirection.BOTH, 0, Set.of(), null));

    assertEquals(Set.of(D1.id(), P1.id(), A1.id(), OPC.id(), C1.id(), B1.id()), ids(graph));
  }

  @Test
  void shouldFilterByTypes() {
    var graph = service.graph(query(null, TopologyDirection.BOTH, 0, Set.of("dataset", "chart"), null));

    assertEquals(Set.of(D1.id(), D2.id(), C1.id(), C2.id()), ids(graph));
    assertEquals(2, graph.edges().size());
  }

  @Test
  void shouldFilterByAssetIncludingChildAssets() {
    var plant = service.graph(query(null, TopologyDirection.BOTH, 0, Set.of(), "plant"));
    var line2 = service.graph(query(null, TopologyDirection.BOTH, 0, Set.of(), "line-2"));

    assertEquals(Set.of(A2.id(), P2.id(), D2.id()), ids(plant));
    assertEquals(Set.of(A2.id(), D2.id()), ids(line2));
  }

  @Test
  void shouldKeepEndpointsNextToResourcesOfFilteredAsset() {
    var withEndpoint = new TopologyService(
        List.of(contributor(List.of(OPC, A1), List.of(edge(OPC, A1)))),
        () -> List.of(asset("line-1", List.of("a1"))));

    var graph = withEndpoint.graph(query(null, TopologyDirection.BOTH, 0, Set.of(), "line-1"));

    assertEquals(Set.of(OPC.id(), A1.id()), ids(graph));
  }

  @Test
  void shouldTruncateAtMaximumNodes() {
    var graph = service.graph(new TopologyQuery(null, TopologyDirection.BOTH, 0, Set.of(), null, 3));

    assertTrue(graph.truncated());
    assertEquals(3, graph.nodes().size());
    graph.edges().forEach(edge -> assertTrue(ids(graph).contains(edge.source()) && ids(graph).contains(edge.target())));
  }

  @Test
  void shouldRejectUnknownFocus() {
    assertThrows(NoSuchElementException.class,
        () -> service.graph(query("adapter:unknown", TopologyDirection.BOTH, 0, Set.of(), null)));
  }

  @Test
  void shouldListDownstreamImpactWithDepthAndPath() {
    var impact = service.impact(A1.id(), TopologyDirection.DOWN, 0);

    assertEquals(List.of(P1.id(), D1.id(), MQTT_OUT.id(), C1.id(), B1.id()),
        impact.stream().map(item -> item.node().id()).toList());
    var dashboard = impact.get(impact.size() - 1);
    assertEquals(4, dashboard.depth());
    assertEquals(List.of(P1.id(), D1.id(), C1.id()), dashboard.path());
    assertEquals(List.of(), impact.get(0).path());
  }

  @Test
  void shouldListUpstreamImpactAndLimitDepth() {
    List<ImpactItem> impact = service.impact(C2.id(), TopologyDirection.UP, 2);

    assertEquals(List.of(D2.id(), P2.id()), impact.stream().map(item -> item.node().id()).toList());
    assertThrows(IllegalArgumentException.class, () -> service.impact(C2.id(), TopologyDirection.BOTH, 0));
    assertThrows(NoSuchElementException.class, () -> service.impact("chart:unknown", TopologyDirection.UP, 0));
  }

  @Test
  void shouldIgnoreFailingContributors() {
    var failing = new TopologyContributor() {
      @Override
      public List<TopologyNodeType> nodeTypes() {
        return List.of();
      }

      @Override
      public TopologyContribution contribute() {
        throw new IllegalStateException("storage down");
      }
    };
    var resilient = new TopologyService(List.of(failing, contributor(List.of(A1), List.of())), List::of);

    assertEquals(Set.of(A1.id()), ids(resilient.graph(TopologyQuery.all())));
  }

  @Test
  void shouldConnectStreamProducersAndConsumersAcrossContributors() {
    var producers = streamContributor(List.of(A1, A2), List.of(
        TopologyStreamLink.produces("s1", A1.id()),
        TopologyStreamLink.produces("shared", A1.id()),
        TopologyStreamLink.produces("shared", A2.id())));
    var consumers = streamContributor(List.of(P1, P2), List.of(
        TopologyStreamLink.consumes("s1", P1.id()),
        TopologyStreamLink.consumes("shared", P2.id()),
        TopologyStreamLink.consumes("no-producer", P2.id())));

    var graph = new TopologyService(List.of(consumers, producers), List::of).graph(TopologyQuery.all());

    assertEquals(Set.of(
        TopologyEdge.of(A1.id(), P1.id(), CoreTopologyTypes.FEEDS),
        TopologyEdge.of(A1.id(), P2.id(), CoreTopologyTypes.FEEDS),
        TopologyEdge.of(A2.id(), P2.id(), CoreTopologyTypes.FEEDS)
    ), Set.copyOf(graph.edges()));
  }

  @Test
  void shouldKeepTheAssetsAContributorStatesNextToLinkedAssets() {
    var ownAssets = new TopologyNode("chart:own", CHART.id(), "p2", "own", TopologyNodeStatus.NONE,
        List.of("line-9"), Map.of());
    var withOwnAssets = new TopologyService(List.of(contributor(List.of(ownAssets), List.of())),
        () -> List.of(asset("plant", List.of("p2"))));

    assertEquals(List.of("line-9", "plant"),
        withOwnAssets.graph(TopologyQuery.all()).nodes().getFirst().assetIds());
    assertEquals(Set.of("chart:own"), ids(withOwnAssets.graph(query(null, TopologyDirection.BOTH, 0, null, "line-9"))));
  }

  @Test
  void shouldNotLetANodeFeedItselfThroughItsOwnStream() {
    var edges = TopologyService.streamEdges(List.of(
        TopologyStreamLink.produces("loop", P1.id()),
        TopologyStreamLink.consumes("loop", P1.id()),
        TopologyStreamLink.consumes("loop", P2.id()),
        TopologyStreamLink.consumes("loop", P2.id())));

    assertEquals(List.of(TopologyEdge.of(P1.id(), P2.id(), CoreTopologyTypes.FEEDS)), edges);
  }

  private static TopologyContributor streamContributor(List<TopologyNode> nodes, List<TopologyStreamLink> streams) {
    return new TopologyContributor() {
      @Override
      public List<TopologyNodeType> nodeTypes() {
        return List.of(ADAPTER, PIPELINE);
      }

      @Override
      public TopologyContribution contribute() {
        return new TopologyContribution(nodes, List.of(), streams);
      }
    };
  }

  private static TopologyQuery query(String focus, TopologyDirection direction, int depth, Set<String> types,
                                     String asset) {
    return new TopologyQuery(focus, direction, depth, types, asset, TopologyQuery.DEFAULT_MAX_NODES);
  }

  private static Set<String> ids(TopologyGraph graph) {
    return Set.copyOf(graph.nodes().stream().map(TopologyNode::id).toList());
  }

  private static TopologyNode node(TopologyNodeType type, String elementId) {
    return new TopologyNode(CoreTopologyTypes.nodeId(type, elementId), type.id(), elementId, elementId,
        TopologyNodeStatus.NONE, List.of(), Map.of());
  }

  private static TopologyNode derived(TopologyNodeType type, String uri) {
    return new TopologyNode(CoreTopologyTypes.nodeId(type, uri), type.id(), null, uri,
        TopologyNodeStatus.NONE, List.of(), Map.of());
  }

  private static TopologyEdge edge(TopologyNode source, TopologyNode target) {
    return TopologyEdge.of(source.id(), target.id(), "flows");
  }

  private static TopologyContributor contributor(List<TopologyNode> nodes, List<TopologyEdge> edges) {
    return new TopologyContributor() {
      @Override
      public List<TopologyNodeType> nodeTypes() {
        return List.of(INBOUND_ENDPOINT, ADAPTER, PIPELINE, DATASET, OUTBOUND_ENDPOINT, CHART, DASHBOARD);
      }

      @Override
      public TopologyContribution contribute() {
        return new TopologyContribution(nodes, edges);
      }
    };
  }

  static SpAssetModel asset(String id, List<String> linkedResourceIds, SpAsset... children) {
    var asset = new SpAssetModel();
    asset.setElementId(id);
    asset.setAssetId(id);
    asset.setAssetLinks(links(linkedResourceIds));
    asset.setAssets(new ArrayList<>(List.of(children)));
    return asset;
  }

  static List<AssetLink> links(List<String> resourceIds) {
    var links = new ArrayList<AssetLink>();
    for (var resourceId : resourceIds) {
      var link = new AssetLink();
      link.setResourceId(resourceId);
      links.add(link);
    }
    return links;
  }
}
