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

import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Helpers shared by the core finding rules.
 */
final class FindingRules {

  private FindingRules() {
  }

  /**
   * Running, also with a warning or error, as opposed to stopped or without a status. Only meaningful for
   * types with a run state, such as adapters and pipelines; their sources are what the rules compare.
   */
  static boolean isActive(TopologyNode node) {
    var status = node.status();
    return status == TopologyNodeStatus.RUNNING
        || status == TopologyNodeStatus.WARNING
        || status == TopologyNodeStatus.ERROR;
  }

  /** Has a run or health status, unlike e.g. endpoints and datasets. */
  static boolean hasStatus(TopologyNode node) {
    return node.status() != null && node.status() != TopologyNodeStatus.NONE;
  }

  static boolean isStopped(TopologyNode node) {
    return node.status() == TopologyNodeStatus.STOPPED;
  }

  static List<String> ids(Collection<TopologyNode> nodes) {
    return nodes.stream().map(TopologyNode::id).toList();
  }

  /** Quoted labels, joined with commas. */
  static String labels(Collection<TopologyNode> nodes) {
    return nodes.stream().map(FindingRules::label).collect(Collectors.joining(", "));
  }

  static String label(TopologyNode node) {
    return "'" + node.label() + "'";
  }
}
