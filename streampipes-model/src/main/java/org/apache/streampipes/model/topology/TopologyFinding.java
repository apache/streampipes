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
 * A problem or hint found in the topology.
 *
 * @param rule           id of the rule that found it
 * @param severity       how urgent it is
 * @param nodeId         the node the finding is about
 * @param relatedNodeIds other nodes involved, e.g. the stopped adapter of a running pipeline
 * @param reason         which case of the rule applies, for rules that find more than one; null otherwise
 * @param message        English description, e.g. for API clients and the findings of contributed rules;
 *                       clients translate the findings of the core rules from rule and reason
 */
@TsModel
public record TopologyFinding(String rule,
                              TopologyFindingSeverity severity,
                              String nodeId,
                              List<String> relatedNodeIds,
                              String reason,
                              String message) {

  public static TopologyFinding of(String rule,
                                   TopologyFindingSeverity severity,
                                   String nodeId,
                                   List<String> relatedNodeIds,
                                   String message) {
    return new TopologyFinding(rule, severity, nodeId, relatedNodeIds, null, message);
  }
}
