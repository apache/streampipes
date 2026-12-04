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
package org.apache.streampipes.resource.management.topology.finding.core;

import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyFinding;
import org.apache.streampipes.model.topology.TopologyFindingSeverity;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.resource.management.topology.CoreTopologyTypes;
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.CHART;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DASHBOARD;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.INBOUND_ENDPOINT;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.PIPELINE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreFindingRulesTest {

  private static final TopologyNodeStatus RUNNING = TopologyNodeStatus.RUNNING;
  private static final TopologyNodeStatus STOPPED = TopologyNodeStatus.STOPPED;
  private static final TopologyNodeStatus NONE = TopologyNodeStatus.NONE;

  @Test
  void brokenChainFindsRunningResourcesFedByStoppedOnes() {
    var adapter = node(ADAPTER, "a1", STOPPED);
    var runningPipeline = node(PIPELINE, "p1", RUNNING);
    var stoppedPipeline = node(PIPELINE, "p2", STOPPED);
    var failingPipeline = node(PIPELINE, "p3", TopologyNodeStatus.ERROR);
    var graph = graph(List.of(adapter, runningPipeline, stoppedPipeline, failingPipeline),
        List.of(edge(adapter, runningPipeline), edge(adapter, stoppedPipeline), edge(adapter, failingPipeline)));

    var findings = new BrokenChainRule().evaluate(graph);

    assertEquals(List.of("pipeline:p1", "pipeline:p3"), findings.stream().map(TopologyFinding::nodeId).toList());
    assertEquals(List.of("adapter:a1"), findings.getFirst().relatedNodeIds());
    assertEquals(TopologyFindingSeverity.ERROR, findings.getFirst().severity());
    assertEquals(BrokenChainRule.REASON_ALL_SOURCES_STOPPED, findings.getFirst().reason());
    assertEquals("'p1' is running, but its source 'a1' is stopped.", findings.getFirst().message());
  }

  @Test
  void brokenChainIsAWarningWhileAnotherSourceStillRuns() {
    var stopped = node(ADAPTER, "a1", STOPPED);
    var running = node(ADAPTER, "a2", RUNNING);
    var pipeline = node(PIPELINE, "p1", RUNNING);
    var graph = graph(List.of(stopped, running, pipeline), List.of(edge(stopped, pipeline), edge(running, pipeline)));

    var findings = new BrokenChainRule().evaluate(graph);

    assertEquals(1, findings.size());
    assertEquals(TopologyFindingSeverity.WARNING, findings.getFirst().severity());
    assertEquals(BrokenChainRule.REASON_SOME_SOURCES_STOPPED, findings.getFirst().reason());
    assertEquals(List.of("adapter:a1"), findings.getFirst().relatedNodeIds());
  }

  @Test
  void brokenChainIgnoresSourcesWithoutStatus() {
    var endpoint = node(INBOUND_ENDPOINT, "opc.tcp://plc:4840", NONE);
    var adapter = node(ADAPTER, "a1", RUNNING);

    assertTrue(new BrokenChainRule().evaluate(graph(List.of(endpoint, adapter), List.of(edge(endpoint, adapter))))
        .isEmpty());
  }

  @Test
  void staleDatasetNeedsReadersAndOnlyStoppedWriters() {
    var stopped = node(PIPELINE, "p1", STOPPED);
    var running = node(PIPELINE, "p2", RUNNING);
    var staleRead = node(DATASET, "stale-read", NONE);
    var staleUnread = node(DATASET, "stale-unread", NONE);
    var partlyWritten = node(DATASET, "partly-written", NONE);
    var chart1 = node(CHART, "c1", NONE);
    var chart2 = node(CHART, "c2", NONE);
    var graph = graph(List.of(stopped, running, staleRead, staleUnread, partlyWritten, chart1, chart2), List.of(
        edge(stopped, staleRead), edge(staleRead, chart1),
        edge(stopped, staleUnread),
        edge(stopped, partlyWritten), edge(running, partlyWritten), edge(partlyWritten, chart2)));

    var findings = new StaleDatasetRule().evaluate(graph);

    assertEquals(1, findings.size());
    assertEquals("dataset:stale-read", findings.getFirst().nodeId());
    assertEquals(List.of("pipeline:p1"), findings.getFirst().relatedNodeIds());
    assertEquals(TopologyFindingSeverity.WARNING, findings.getFirst().severity());
    assertEquals(StaleDatasetRule.REASON_WRITERS_STOPPED, findings.getFirst().reason());
  }

  @Test
  void staleDatasetHintsAtReadDatasetsThatNothingWrites() {
    var withoutWriter = node(DATASET, "imported", NONE);
    var unread = node(DATASET, "unread", NONE);
    var chart = node(CHART, "c1", NONE);

    var findings = new StaleDatasetRule().evaluate(
        graph(List.of(withoutWriter, unread, chart), List.of(edge(withoutWriter, chart))));

    assertEquals(List.of("dataset:imported"), findings.stream().map(TopologyFinding::nodeId).toList());
    assertEquals(TopologyFindingSeverity.INFO, findings.getFirst().severity());
    assertEquals(StaleDatasetRule.REASON_NO_WRITER, findings.getFirst().reason());
  }

  @Test
  void orphanedDatasetHasNeitherWriterNorReader() {
    var pipeline = node(PIPELINE, "p1", RUNNING);
    var written = node(DATASET, "written", NONE);
    var orphaned = node(DATASET, "orphaned", NONE);

    var findings = new OrphanedDatasetRule().evaluate(
        graph(List.of(pipeline, written, orphaned), List.of(edge(pipeline, written))));

    assertEquals(List.of("dataset:orphaned"), findings.stream().map(TopologyFinding::nodeId).toList());
    assertEquals(TopologyFindingSeverity.INFO, findings.getFirst().severity());
  }

  @Test
  void unusedAdapterIsRunningWithoutReaders() {
    var used = node(ADAPTER, "used", RUNNING);
    var unused = node(ADAPTER, "unused", RUNNING);
    var stopped = node(ADAPTER, "stopped", STOPPED);
    var pipeline = node(PIPELINE, "p1", RUNNING);

    var findings = new UnusedAdapterRule().evaluate(
        graph(List.of(used, unused, stopped, pipeline), List.of(edge(used, pipeline))));

    assertEquals(List.of("adapter:unused"), findings.stream().map(TopologyFinding::nodeId).toList());
  }

  @Test
  void chartOnMissingDataNamesTheReasonAndTheDashboards() {
    var dataset = node(DATASET, "d1", NONE);
    var healthy = node(CHART, "healthy", NONE);
    var schemaChanged = node(CHART, "schema-changed", TopologyNodeStatus.WARNING);
    var withoutDataset = node(CHART, "without-dataset", NONE);
    var dashboard = node(DASHBOARD, "b1", NONE);
    var graph = graph(List.of(dataset, healthy, schemaChanged, withoutDataset, dashboard), List.of(
        edge(dataset, healthy), edge(dataset, schemaChanged), edge(withoutDataset, dashboard)));

    var findings = new ChartOnMissingDataRule().evaluate(graph);

    assertEquals(List.of("chart:schema-changed", "chart:without-dataset"),
        findings.stream().map(TopologyFinding::nodeId).toList());
    assertEquals(ChartOnMissingDataRule.REASON_SCHEMA_CHANGED, findings.get(0).reason());
    assertEquals(ChartOnMissingDataRule.REASON_NO_DATASET, findings.get(1).reason());
    assertEquals(List.of("dashboard:b1"), findings.get(1).relatedNodeIds());
  }

  @Test
  void sharedEndpointCountsReadersOfTheSameTopicOnly() {
    var broker = node(INBOUND_ENDPOINT, "tcp://broker:1883", NONE);
    var a1 = node(ADAPTER, "a1", RUNNING);
    var a2 = node(ADAPTER, "a2", RUNNING);
    var a3 = node(ADAPTER, "a3", RUNNING);
    var graph = graph(List.of(broker, a1, a2, a3), List.of(
        topicEdge(broker, a1, "plant/line1"), topicEdge(broker, a2, "plant/line1"), topicEdge(broker, a3, "plant/line2")));

    var findings = new SharedEndpointRule().evaluate(graph);

    assertEquals(1, findings.size());
    assertEquals("inbound-endpoint:tcp://broker:1883", findings.getFirst().nodeId());
    assertEquals(SharedEndpointRule.REASON_SAME_TOPIC, findings.getFirst().reason());
    assertEquals(List.of("adapter:a1", "adapter:a2"), findings.getFirst().relatedNodeIds());
    assertEquals("2 resources read topic 'plant/line1' from 'tcp://broker:1883': 'a1', 'a2'.",
        findings.getFirst().message());
  }

  @Test
  void sharedEndpointTreatsNatsSubjectsAsTopics() {
    var nats = node(INBOUND_ENDPOINT, "nats://broker:4222", NONE);
    var a1 = node(ADAPTER, "a1", RUNNING);
    var a2 = node(ADAPTER, "a2", RUNNING);
    var graph = graph(List.of(nats, a1, a2), List.of(
        channelEdge(nats, a1, EndpointAttributes.SUBJECT, "line1.>"),
        channelEdge(nats, a2, EndpointAttributes.SUBJECT, "line2.>")));

    assertTrue(new SharedEndpointRule().evaluate(graph).isEmpty());
  }

  @Test
  void sharedEndpointCountsEveryReaderOfADeviceWithoutTopics() {
    var plc = node(INBOUND_ENDPOINT, "s7://plc:102", NONE);
    var singleReader = node(INBOUND_ENDPOINT, "s7://other:102", NONE);
    var a1 = node(ADAPTER, "a1", RUNNING);
    var a2 = node(ADAPTER, "a2", STOPPED);
    var a3 = node(ADAPTER, "a3", RUNNING);
    var graph = graph(List.of(plc, singleReader, a1, a2, a3),
        List.of(edge(plc, a1), edge(plc, a2), edge(singleReader, a3)));

    var findings = new SharedEndpointRule().evaluate(graph);

    assertEquals(List.of("inbound-endpoint:s7://plc:102"), findings.stream().map(TopologyFinding::nodeId).toList());
    assertEquals(SharedEndpointRule.REASON_SAME_DEVICE, findings.getFirst().reason());
  }

  private static TopologyGraphIndex graph(List<TopologyNode> nodes, List<TopologyEdge> edges) {
    var types = new LinkedHashMap<String, TopologyNodeType>();
    Stream.of(INBOUND_ENDPOINT, ADAPTER, PIPELINE, DATASET, CHART, DASHBOARD)
        .forEach(type -> types.put(type.id(), type));
    var byId = new LinkedHashMap<String, TopologyNode>();
    nodes.forEach(node -> byId.put(node.id(), node));
    return new TopologyGraphIndex(types, byId, edges);
  }

  private static TopologyNode node(TopologyNodeType type, String key, TopologyNodeStatus status) {
    return new TopologyNode(CoreTopologyTypes.nodeId(type, key), type.id(), key, key, status, List.of(), Map.of());
  }

  private static TopologyEdge edge(TopologyNode source, TopologyNode target) {
    return TopologyEdge.of(source.id(), target.id(), "feeds");
  }

  private static TopologyEdge topicEdge(TopologyNode source, TopologyNode target, String topic) {
    return channelEdge(source, target, EndpointAttributes.TOPIC, topic);
  }

  private static TopologyEdge channelEdge(TopologyNode source, TopologyNode target, String key, String channel) {
    return new TopologyEdge(source.id(), target.id(), "feeds", List.of(new EndpointAttribute(key, key, channel)));
  }
}
