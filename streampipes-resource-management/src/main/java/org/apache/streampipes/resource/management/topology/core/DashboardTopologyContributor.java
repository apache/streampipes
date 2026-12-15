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

package org.apache.streampipes.resource.management.topology.core;

import org.apache.streampipes.model.dashboard.DashboardItem;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.storage.api.explorer.IDashboardStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.CHART;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DASHBOARD;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.SHOWN_IN;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Dashboards and the charts placed on them ({@code widgets[].dataViewElementId}).
 */
public class DashboardTopologyContributor implements TopologyContributor {

  private final IDashboardStorage dashboardStorage;

  public DashboardTopologyContributor(IDashboardStorage dashboardStorage) {
    this.dashboardStorage = dashboardStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(DASHBOARD);
  }

  @Override
  public TopologyContribution contribute() {
    var nodes = new ArrayList<TopologyNode>();
    var edges = new ArrayList<TopologyEdge>();
    for (var dashboard : dashboardStorage.findAll()) {
      var dashboardNodeId = nodeId(DASHBOARD, dashboard.getElementId());
      nodes.add(new TopologyNode(dashboardNodeId, DASHBOARD.id(), dashboard.getElementId(), dashboard.getName(),
          TopologyNodeStatus.NONE, List.of(), Map.of()));
      if (dashboard.getWidgets() != null) {
        dashboard.getWidgets().stream()
            .map(DashboardItem::getDataViewElementId)
            .filter(Objects::nonNull)
            .distinct()
            .forEach(chartId -> edges.add(TopologyEdge.of(nodeId(CHART, chartId), dashboardNodeId, SHOWN_IN)));
      }
    }
    return new TopologyContribution(nodes, edges);
  }
}
