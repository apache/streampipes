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
import org.apache.streampipes.resource.management.topology.TopologyGraphIndex;

import java.util.List;

/**
 * Checks the topology for problems and hints, e.g. a running pipeline whose adapter is stopped.
 *
 * <p>Register implementations as Spring beans; all beans of this type are evaluated. Core rules are
 * registered the same way. A rule only reads the graph, which also holds the nodes of contributed
 * types, so a rule can check contributed resources as well. Findings about nodes that are not in the
 * graph are dropped.</p>
 */
public interface TopologyFindingRule {

  TopologyFindingRuleDescription description();

  /**
   * @param graph the complete topology; shared with other callers, so it must not be changed
   */
  List<TopologyFinding> evaluate(TopologyGraphIndex graph);
}
