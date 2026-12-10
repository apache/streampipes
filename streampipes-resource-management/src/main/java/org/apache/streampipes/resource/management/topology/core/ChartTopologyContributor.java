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

import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.DataExplorerWidgetHealthStatus;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.DatasetResolver;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.CHART;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.QUERIED_BY;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Charts and the datasets they query. A source config refers to its dataset by element ID; the
 * dataset name is only used for source configs without an ID or with an ID of no existing dataset
 * ({@link ChartDatasetReference}).
 */
public class ChartTopologyContributor implements TopologyContributor {

  private static final String WIDGET_TITLE = "widgetTitle";

  private final IChartStorage chartStorage;
  private final IDatasetMetadataStorage datasetStorage;

  public ChartTopologyContributor(IChartStorage chartStorage,
                                  IDatasetMetadataStorage datasetStorage) {
    this.chartStorage = chartStorage;
    this.datasetStorage = datasetStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(CHART);
  }

  @Override
  public TopologyContribution contribute() {
    var nodes = new ArrayList<TopologyNode>();
    var edges = new ArrayList<TopologyEdge>();
    var datasets = datasetStorage.findAll();
    for (var chart : chartStorage.findAll()) {
      var chartNodeId = nodeId(CHART, chart.getElementId());
      nodes.add(new TopologyNode(chartNodeId, CHART.id(), chart.getElementId(), title(chart),
          chart.getHealthStatus() == DataExplorerWidgetHealthStatus.REQUIRES_ATTENTION
              ? TopologyNodeStatus.WARNING
              : TopologyNodeStatus.NONE,
          List.of(),
          chart.getWidgetType() != null ? Map.of("widgetType", chart.getWidgetType()) : Map.of()));
      datasetIds(chart, datasets).forEach(datasetId -> edges.add(
          TopologyEdge.of(nodeId(DATASET, datasetId), chartNodeId, QUERIED_BY)));
    }
    return new TopologyContribution(nodes, edges);
  }

  static List<String> datasetIds(DataExplorerWidgetModel chart, List<DatasetMetadata> datasets) {
    Set<String> existingIds = datasets.stream()
        .map(DatasetMetadata::getElementId)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
    Set<String> existingNames = datasets.stream()
        .map(DatasetMetadata::getMeasureName)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
    return ChartDatasetReference.sourceConfigs(chart).stream()
        .flatMap(sourceConfig -> datasets.stream()
            .filter(dataset -> dataset.getElementId() != null)
            .filter(dataset -> DatasetResolver.references(
                sourceConfig, dataset, existingIds::contains, existingNames::contains))
            .map(DatasetMetadata::getElementId))
        .distinct()
        .toList();
  }

  private static String title(DataExplorerWidgetModel chart) {
    var appearance = chart.getBaseAppearanceConfig();
    var title = appearance != null ? appearance.get(WIDGET_TITLE) : null;
    return title != null ? title.toString() : chart.getElementId();
  }
}
