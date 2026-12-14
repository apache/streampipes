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

import org.apache.streampipes.model.topology.TopologyFinding;
import org.apache.streampipes.model.topology.TopologyFindingRuleDescription;
import org.apache.streampipes.model.topology.TopologyFindingSeverity;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;
import org.apache.streampipes.resource.management.topology.finding.TopologyFindingRule;

import java.util.List;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;

/**
 * A running adapter whose data nothing in the topology reads: it uses the source and the broker for
 * nothing, unless a function reads it, which the topology does not show yet.
 */
public class UnusedAdapterRule implements TopologyFindingRule {

  public static final String ID = "unused-adapter";

  @Override
  public TopologyFindingRuleDescription description() {
    return new TopologyFindingRuleDescription(ID, "Unused adapter",
        "A running adapter whose data no pipeline reads. Functions are not part of the topology, so an adapter "
            + "that only a function reads appears here as well.",
        null);
  }

  @Override
  public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
    return graph.nodesOfType(ADAPTER.id()).stream()
        .filter(adapter -> adapter.status() == TopologyNodeStatus.RUNNING && graph.outgoing(adapter.id()).isEmpty())
        .map(adapter -> TopologyFinding.of(ID, TopologyFindingSeverity.INFO, adapter.id(), List.of(),
            "%s is running, but nothing reads its data.".formatted(FindingRules.label(adapter))))
        .toList();
  }
}
