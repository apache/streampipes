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

import org.apache.streampipes.model.dataset.DataExplorerWidgetHealthStatus;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.storage.api.explorer.IChartStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.CHART;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.QUERIED_BY;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Charts and the datasets they query ({@code dataConfig.sourceConfigs[].measureName}).
 */
public class ChartTopologyContributor implements TopologyContributor {

  private static final String SOURCE_CONFIGS = "sourceConfigs";
  private static final String MEASURE_NAME = "measureName";
  private static final String WIDGET_TITLE = "widgetTitle";

  private final IChartStorage chartStorage;

  public ChartTopologyContributor(IChartStorage chartStorage) {
    this.chartStorage = chartStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(CHART);
  }

  @Override
  public TopologyContribution contribute() {
    var nodes = new ArrayList<TopologyNode>();
    var edges = new ArrayList<TopologyEdge>();
    for (var chart : chartStorage.findAll()) {
      var chartNodeId = nodeId(CHART, chart.getElementId());
      nodes.add(new TopologyNode(chartNodeId, CHART.id(), chart.getElementId(), title(chart),
          chart.getHealthStatus() == DataExplorerWidgetHealthStatus.REQUIRES_ATTENTION
              ? TopologyNodeStatus.WARNING
              : TopologyNodeStatus.NONE,
          List.of(),
          chart.getWidgetType() != null ? Map.of("widgetType", chart.getWidgetType()) : Map.of()));
      measureNames(chart).forEach(measure -> edges.add(
          TopologyEdge.of(nodeId(DATASET, measure), chartNodeId, QUERIED_BY)));
    }
    return new TopologyContribution(nodes, edges);
  }

  static List<String> measureNames(DataExplorerWidgetModel chart) {
    if (chart.getDataConfig() == null || !(chart.getDataConfig().get(SOURCE_CONFIGS) instanceof List<?> sources)) {
      return List.of();
    }
    return sources.stream()
        .filter(Map.class::isInstance)
        .map(source -> ((Map<?, ?>) source).get(MEASURE_NAME))
        .filter(String.class::isInstance)
        .map(String.class::cast)
        .distinct()
        .toList();
  }

  private static String title(DataExplorerWidgetModel chart) {
    var appearance = chart.getBaseAppearanceConfig();
    var title = appearance != null ? appearance.get(WIDGET_TITLE) : null;
    return title != null ? title.toString() : chart.getElementId();
  }
}
