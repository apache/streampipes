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

import java.util.ArrayList;
import java.util.List;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.CHART;

/**
 * A chart without a dataset, e.g. because the dataset was deleted, or one that needs attention after its
 * dataset's schema changed. The dashboards that show the chart are related.
 */
public class ChartOnMissingDataRule implements TopologyFindingRule {

  public static final String ID = "chart-on-missing-data";
  public static final String REASON_NO_DATASET = "no-dataset";
  public static final String REASON_SCHEMA_CHANGED = "schema-changed";

  @Override
  public TopologyFindingRuleDescription description() {
    return new TopologyFindingRuleDescription(ID, "Chart on missing data",
        "A chart whose dataset no longer exists, or that needs attention after the schema of its dataset changed.",
        null);
  }

  @Override
  public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
    var findings = new ArrayList<TopologyFinding>();
    for (var chart : graph.nodesOfType(CHART.id())) {
      var dashboards = FindingRules.ids(graph.targets(chart.id()));
      if (graph.incoming(chart.id()).isEmpty()) {
        findings.add(new TopologyFinding(ID, TopologyFindingSeverity.WARNING, chart.id(), dashboards,
            REASON_NO_DATASET, "%s reads no existing dataset.".formatted(FindingRules.label(chart))));
      } else if (chart.status() == TopologyNodeStatus.WARNING) {
        findings.add(new TopologyFinding(ID, TopologyFindingSeverity.WARNING, chart.id(), dashboards,
            REASON_SCHEMA_CHANGED,
            "%s needs attention after the schema of its dataset changed.".formatted(FindingRules.label(chart))));
      }
    }
    return findings;
  }
}
