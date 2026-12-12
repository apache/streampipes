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

/**
 * A running resource, e.g. a pipeline, fed by a stopped one, e.g. its adapter. An error if every source
 * with a status is stopped, since the resource then gets no data; a warning if only some are.
 */
public class BrokenChainRule implements TopologyFindingRule {

  public static final String ID = "broken-chain";
  public static final String REASON_ALL_SOURCES_STOPPED = "all-sources-stopped";
  public static final String REASON_SOME_SOURCES_STOPPED = "some-sources-stopped";

  @Override
  public TopologyFindingRuleDescription description() {
    return new TopologyFindingRuleDescription(ID, "Broken chain",
        "A running resource whose source is stopped, e.g. a pipeline whose adapter is stopped. It gets no "
            + "data, or only part of it if other sources still run.",
        null);
  }

  @Override
  public List<TopologyFinding> evaluate(TopologyGraphIndex graph) {
    var findings = new ArrayList<TopologyFinding>();
    for (var node : graph.nodes()) {
      if (!FindingRules.isActive(node)) {
        continue;
      }
      var sources = graph.sources(node.id()).stream().filter(FindingRules::hasStatus).toList();
      var stoppedSources = sources.stream().filter(FindingRules::isStopped).toList();
      if (stoppedSources.isEmpty()) {
        continue;
      }
      var all = stoppedSources.size() == sources.size();
      findings.add(new TopologyFinding(ID,
          all ? TopologyFindingSeverity.ERROR : TopologyFindingSeverity.WARNING,
          node.id(),
          FindingRules.ids(stoppedSources),
          all ? REASON_ALL_SOURCES_STOPPED : REASON_SOME_SOURCES_STOPPED,
          (all ? "%s is running, but its source %s is stopped."
              : "%s is running, but its source %s is stopped; other sources still run.").formatted(
              FindingRules.label(node), FindingRules.labels(stoppedSources))));
    }
    return findings;
  }
}
