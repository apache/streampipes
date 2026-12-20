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
package org.apache.streampipes.model.topology;

import org.apache.streampipes.model.shared.annotation.TsModel;

import java.util.List;

/**
 * The result of checking the topology.
 *
 * @param rules       the rules that were checked, also those without findings
 * @param failedRules ids of rules that could not be checked, e.g. because they failed; their findings
 *                    are missing
 * @param findings    the findings, most severe first
 * @param nodeTypes   the types of the nodes
 * @param nodes       every node a finding names, as the subject or a related node, so that clients can
 *                    show the findings without loading the graph
 */
@TsModel
public record TopologyFindings(List<TopologyFindingRuleDescription> rules,
                               List<String> failedRules,
                               List<TopologyFinding> findings,
                               List<TopologyNodeType> nodeTypes,
                               List<TopologyNode> nodes) {
}
