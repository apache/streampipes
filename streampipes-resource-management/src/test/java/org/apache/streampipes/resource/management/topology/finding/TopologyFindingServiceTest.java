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
package org.apache.streampipes.resource.management.topology.finding;

import org.apache.streampipes.model.topology.TopologyFinding;
import org.apache.streampipes.model.topology.TopologyFindingRuleDescription;
import org.apache.streampipes.model.topology.TopologyFindingSeverity;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.topology.CoreTopologyTypes;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;
import org.apache.streampipes.resource.management.topology.TopologyService;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TopologyFindingServiceTest {

  private static final TopologyNode ALPHA = adapter("alpha");
  private static final TopologyNode BETA = adapter("beta");

  private final TopologyService topologyService = new TopologyService(List.of(new TopologyContributor() {
    @Override
    public List<TopologyNodeType> nodeTypes() {
      return List.of(ADAPTER);
    }

    @Override
    public TopologyContribution contribute() {
      return TopologyContribution.nodes(List.of(BETA, ALPHA));
    }
  }), List::of);

  @Test
  void shouldSortBySeverityThenRuleThenLabel() {
    var hint = rule("hint", graph -> List.of(
        finding("hint", TopologyFindingSeverity.INFO, BETA), finding("hint", TopologyFindingSeverity.INFO, ALPHA)));
    var problem = rule("problem", graph -> List.of(finding("problem", TopologyFindingSeverity.ERROR, BETA)));

    var result = new TopologyFindingService(topologyService, List.of(hint, problem)).findings();

    assertEquals(List.of("hint", "problem"), result.rules().stream().map(TopologyFindingRuleDescription::id).toList());
    assertEquals(List.of("problem:adapter:beta", "hint:adapter:alpha", "hint:adapter:beta"),
        result.findings().stream().map(finding -> finding.rule() + ":" + finding.nodeId()).toList());
  }

  @Test
  void shouldListFailingRulesAndLeaveOutFindingsAboutUnknownNodes() {
    var failing = rule("failing", graph -> {
      throw new IllegalStateException("broken rule");
    });
    var unknownNode = rule("unknown", graph -> List.of(
        TopologyFinding.of("unknown", TopologyFindingSeverity.WARNING, "adapter:deleted", List.of(), "gone"),
        finding("unknown", TopologyFindingSeverity.WARNING, ALPHA)));

    var result = new TopologyFindingService(topologyService, List.of(failing, unknownNode)).findings();

    assertEquals(List.of("failing", "unknown"),
        result.rules().stream().map(TopologyFindingRuleDescription::id).toList());
    assertEquals(List.of("failing"), result.failedRules());
    assertEquals(List.of("adapter:alpha"), result.findings().stream().map(TopologyFinding::nodeId).toList());
  }

  @Test
  void shouldSkipRulesThatReuseAnId() {
    var first = rule("same", graph -> List.of(finding("same", TopologyFindingSeverity.INFO, ALPHA)));
    var second = rule("same", graph -> List.of(finding("same", TopologyFindingSeverity.INFO, BETA)));

    var result = new TopologyFindingService(topologyService, List.of(first, second)).findings();

    assertEquals(1, result.rules().size());
    assertEquals(List.of("same"), result.failedRules());
    assertEquals(List.of("adapter:alpha"), result.findings().stream().map(TopologyFinding::nodeId).toList());
  }

  @Test
  void shouldReturnTheNodesTheFindingsNameEachOnce() {
    var rule = rule("related", graph -> List.of(
        TopologyFinding.of("related", TopologyFindingSeverity.ERROR, ALPHA.id(), List.of(BETA.id(), "adapter:gone"),
            "alpha"),
        TopologyFinding.of("related", TopologyFindingSeverity.ERROR, BETA.id(), List.of(ALPHA.id()), "beta")));

    var result = new TopologyFindingService(topologyService, List.of(rule)).findings();

    assertEquals(List.of("adapter:alpha", "adapter:beta"), result.nodes().stream().map(TopologyNode::id).toList());
    assertEquals(List.of("adapter"), result.nodeTypes().stream().map(TopologyNodeType::id).toList());
  }

  private static TopologyFindingRule rule(String id, Function<TopologyGraphIndex, List<TopologyFinding>> evaluate) {
    return new TopologyFindingRule() {
      @Override
      public TopologyFindingRuleDescription description() {
        return new TopologyFindingRuleDescription(id, id, id, null);
      }

      @Override
      public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
        return evaluate.apply(graph);
      }
    };
  }

  private static TopologyFinding finding(String rule, TopologyFindingSeverity severity, TopologyNode node) {
    return TopologyFinding.of(rule, severity, node.id(), List.of(), node.label());
  }

  private static TopologyNode adapter(String key) {
    return new TopologyNode(CoreTopologyTypes.nodeId(ADAPTER, key), ADAPTER.id(), key, key,
        TopologyNodeStatus.RUNNING, List.of(), Map.of());
  }
}
