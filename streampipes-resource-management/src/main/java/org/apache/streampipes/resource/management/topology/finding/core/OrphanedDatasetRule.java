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
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;
import org.apache.streampipes.resource.management.topology.finding.TopologyFindingRule;

import java.util.List;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;

/**
 * A dataset that nothing writes and nothing reads, e.g. left over after its pipeline was deleted.
 */
public class OrphanedDatasetRule implements TopologyFindingRule {

  public static final String ID = "orphaned-dataset";

  @Override
  public TopologyFindingRuleDescription description() {
    return new TopologyFindingRuleDescription(ID, "Orphaned dataset",
        "A dataset that no pipeline writes and no chart reads, e.g. left over after its pipeline was deleted.",
        null);
  }

  @Override
  public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
    return graph.nodesOfType(DATASET.id()).stream()
        .filter(dataset -> graph.incoming(dataset.id()).isEmpty() && graph.outgoing(dataset.id()).isEmpty())
        .map(dataset -> TopologyFinding.of(ID, TopologyFindingSeverity.INFO, dataset.id(), List.of(),
            "Nothing writes or reads %s.".formatted(FindingRules.label(dataset))))
        .toList();
  }
}
