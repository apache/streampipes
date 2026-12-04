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
import org.apache.streampipes.model.topology.TopologyFindings;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;
import org.apache.streampipes.resource.management.topology.TopologyService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * Evaluates all finding rules on the current topology snapshot.
 */
public class TopologyFindingService {

  private static final Logger LOG = LoggerFactory.getLogger(TopologyFindingService.class);

  private final TopologyService topologyService;
  private final List<TopologyFindingRule> rules;

  public TopologyFindingService(TopologyService topologyService, List<TopologyFindingRule> rules) {
    this.topologyService = topologyService;
    this.rules = rules;
  }

  /**
   * The findings of all rules, most severe first, then in rule order, with the nodes they name.
   *
   * <p>A rule that fails, or that reuses the id of an earlier rule, is listed as failed and its findings
   * are left out, so that clients do not report a clean topology that was not fully checked.</p>
   */
  public TopologyFindings findings() {
    var graph = topologyService.index();
    var descriptions = new LinkedHashMap<String, TopologyFindingRuleDescription>();
    var failedRules = new ArrayList<String>();
    var findings = new ArrayList<TopologyFinding>();
    for (var rule : rules) {
      var ruleId = rule.getClass().getName();
      try {
        var description = rule.description();
        ruleId = description.id();
        if (descriptions.containsKey(ruleId)) {
          LOG.warn("Topology finding rule {} reuses the id {}; it is skipped", rule.getClass().getName(), ruleId);
          failedRules.add(ruleId);
          continue;
        }
        descriptions.put(ruleId, description);
        var ruleFindings = rule.evaluate(graph).stream()
            .filter(finding -> finding != null && finding.severity() != null)
            .filter(finding -> finding.nodeId() != null && graph.node(finding.nodeId()).isPresent())
            .toList();
        findings.addAll(ruleFindings);
      } catch (RuntimeException e) {
        LOG.warn("Topology finding rule {} failed", rule.getClass().getName(), e);
        failedRules.add(ruleId);
      }
    }

    var ruleOrder = new HashMap<String, Integer>();
    descriptions.keySet().forEach(id -> ruleOrder.put(id, ruleOrder.size()));
    findings.sort(Comparator
        .comparing((TopologyFinding finding) -> finding.severity().ordinal())
        .thenComparing(finding -> ruleOrder.getOrDefault(finding.rule(), Integer.MAX_VALUE))
        .thenComparing(finding -> label(graph, finding.nodeId()), String.CASE_INSENSITIVE_ORDER));

    return new TopologyFindings(
        List.copyOf(descriptions.values()),
        failedRules,
        findings,
        List.copyOf(graph.nodeTypes().values()),
        namedNodes(graph, findings));
  }

  /** The subject and related nodes of the findings that are in the graph, each once. */
  private static List<TopologyNode> namedNodes(TopologyGraphIndex graph, List<TopologyFinding> findings) {
    var nodeIds = new LinkedHashSet<String>();
    for (var finding : findings) {
      nodeIds.add(finding.nodeId());
      if (finding.relatedNodeIds() != null) {
        nodeIds.addAll(finding.relatedNodeIds());
      }
    }
    return nodeIds.stream()
        .map(graph::node)
        .flatMap(Optional::stream)
        .toList();
  }

  private static String label(TopologyGraphIndex graph, String nodeId) {
    return graph.node(nodeId).map(node -> String.valueOf(node.label())).orElse("");
  }
}
