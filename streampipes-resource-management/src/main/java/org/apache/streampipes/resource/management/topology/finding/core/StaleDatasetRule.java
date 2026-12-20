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

import java.util.ArrayList;
import java.util.List;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;

/**
 * A dataset that is read, e.g. by charts, but no longer written: every resource that writes it is
 * stopped (a warning), or nothing writes it at all (a hint, since imported data looks the same as data
 * whose pipeline was deleted).
 */
public class StaleDatasetRule implements TopologyFindingRule {

  public static final String ID = "stale-dataset";
  public static final String REASON_WRITERS_STOPPED = "writers-stopped";
  public static final String REASON_NO_WRITER = "no-writer";

  @Override
  public TopologyFindingRuleDescription description() {
    return new TopologyFindingRuleDescription(ID, "Stale dataset",
        "A dataset that charts or other resources read, while every pipeline that writes it is stopped, or "
            + "that nothing writes, e.g. because its pipeline was deleted or its data was imported.",
        null);
  }

  @Override
  public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
    var findings = new ArrayList<TopologyFinding>();
    for (var dataset : graph.nodesOfType(DATASET.id())) {
      if (graph.outgoing(dataset.id()).isEmpty()) {
        continue;
      }
      if (graph.incoming(dataset.id()).isEmpty()) {
        findings.add(new TopologyFinding(ID, TopologyFindingSeverity.INFO, dataset.id(), List.of(),
            REASON_NO_WRITER, "%s is read, but nothing writes it.".formatted(FindingRules.label(dataset))));
        continue;
      }
      var writers = graph.sources(dataset.id()).stream().filter(FindingRules::hasStatus).toList();
      if (!writers.isEmpty() && writers.stream().allMatch(FindingRules::isStopped)) {
        findings.add(new TopologyFinding(ID, TopologyFindingSeverity.WARNING, dataset.id(),
            FindingRules.ids(writers), REASON_WRITERS_STOPPED,
            "%s is read, but nothing writes it: %s is stopped.".formatted(
                FindingRules.label(dataset), FindingRules.labels(writers))));
      }
    }
    return findings;
  }
}
