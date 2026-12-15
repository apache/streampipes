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
import org.apache.streampipes.model.topology.TopologyFindingRuleDescription;
import org.apache.streampipes.model.topology.TopologyFindingSeverity;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.endpoint.EndpointAttributes;
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;
import org.apache.streampipes.resource.management.topology.finding.TopologyFindingRule;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.INBOUND_ENDPOINT;

/**
 * Several resources that read the same source, a consolidation hint.
 *
 * <p>For brokers, where every resource reads a topic or subject ({@link EndpointAttributes#CHANNELS}), only
 * resources that read the same one count:
 * several adapters on one broker are normal. For sources without topics, e.g. a PLC or a database,
 * every additional reader is an additional connection to the device.</p>
 */
public class SharedEndpointRule implements TopologyFindingRule {

  public static final String ID = "shared-endpoint";
  public static final String REASON_SAME_TOPIC = "same-topic";
  public static final String REASON_SAME_DEVICE = "same-device";

  @Override
  public TopologyFindingRuleDescription description() {
    return new TopologyFindingRuleDescription(ID, "Shared endpoint",
        "Several adapters that read the same topic of a broker, or connect to the same device or database. "
            + "One adapter could provide the data for all of them.",
        null);
  }

  @Override
  public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
    var findings = new ArrayList<TopologyFinding>();
    for (var endpoint : graph.nodesOfType(INBOUND_ENDPOINT.id())) {
      var readersByTopic = new LinkedHashMap<String, Set<String>>();
      var readersWithoutTopic = new LinkedHashSet<String>();
      for (var edge : graph.outgoing(endpoint.id())) {
        var topic = topic(edge);
        if (topic != null) {
          readersByTopic.computeIfAbsent(topic, key -> new LinkedHashSet<>()).add(edge.target());
        } else {
          readersWithoutTopic.add(edge.target());
        }
      }
      readersByTopic.forEach((topic, readers) -> {
        if (readers.size() > 1) {
          findings.add(new TopologyFinding(ID, TopologyFindingSeverity.INFO, endpoint.id(), List.copyOf(readers),
              REASON_SAME_TOPIC, "%d resources read topic '%s' from %s: %s.".formatted(
                  readers.size(), topic, FindingRules.label(endpoint), labels(graph, readers))));
        }
      });
      if (readersByTopic.isEmpty() && readersWithoutTopic.size() > 1) {
        findings.add(new TopologyFinding(ID, TopologyFindingSeverity.INFO, endpoint.id(),
            List.copyOf(readersWithoutTopic), REASON_SAME_DEVICE, "%d resources connect to %s: %s.".formatted(
                readersWithoutTopic.size(), FindingRules.label(endpoint), labels(graph, readersWithoutTopic))));
      }
    }
    return findings;
  }

  /** The topic, subject or other channel the edge reads, or null for sources without channels. */
  private static String topic(TopologyEdge edge) {
    return edge.attributes() == null ? null : edge.attributes().stream()
        .filter(attribute -> EndpointAttributes.CHANNELS.contains(attribute.getKey()))
        .map(attribute -> attribute.getValue())
        .filter(Objects::nonNull)
        .findFirst()
        .orElse(null);
  }

  private static String labels(TopologyGraphIndex graph, Set<String> nodeIds) {
    List<TopologyNode> nodes = nodeIds.stream().map(graph.nodesById()::get).filter(Objects::nonNull).toList();
    return FindingRules.labels(nodes);
  }
}
