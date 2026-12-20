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

package org.apache.streampipes.resource.management;

import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.ChartSummaryDto;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.springframework.security.core.Authentication;

public class ChartResourceManager
    extends CrudResourceManager<DataExplorerWidgetModel, IChartStorage> {

  private final DashboardResourceManager dashboardManager;
  private final IDatasetMetadataStorage datasetStorage;

  public ChartResourceManager(DashboardResourceManager dashboardManager,
                              IChartStorage db,
                              IDatasetMetadataStorage datasetStorage,
                              PermissionResourceManager permissionResourceManager,
                              ResourceDeletionManager resourceDeletionManager) {
    super(db, DataExplorerWidgetModel.class, permissionResourceManager, resourceDeletionManager);
    this.dashboardManager = dashboardManager;
    this.datasetStorage = datasetStorage;
  }

  public ResourceSummaryDto<ChartSummaryDto> getSummary(Authentication auth) {
    var charts = findAll()
        .stream()
        .filter(chart -> permissionEvaluator.hasPermission(auth, chart.getElementId(), "READ"))
        .map(chart -> new ChartSummaryDto(
            chart.getElementId(),
            getChartName(chart),
            getDatasetName(chart),
            getCreatedAt(chart),
            getLastModified(chart),
            chart.getWidgetType(),
            isMultiSourceChart(chart),
            chart.getHealthStatus()
        ))
        .toList();

    return new ResourceSummaryDto<>(charts, charts.size());
  }

  @Override
  public void delete(String elementId) {
    deleteDataViewsFromDashboard(elementId);
    super.delete(elementId);
  }

  private void deleteDataViewsFromDashboard(String widgetElementId) {
    dashboardManager.findAll().stream()
        .filter(dashboard -> dashboard.getWidgets().removeIf(w -> w.getDataViewElementId().equals(widgetElementId)))
        .forEach(dashboardManager::update);
  }

  private boolean isMultiSourceChart(DataExplorerWidgetModel chart) {
    return chart != null && ChartDatasetReference.sourceConfigs(chart).size() > 1;
  }

  /**
   * Returns the current name of the dataset of the first source config, or the name stored in the source config if
   * it has no dataset ID or the ID does not belong to any dataset.
   */
  private String getDatasetName(DataExplorerWidgetModel chart) {
    if (chart == null) {
      return null;
    }
    return ChartDatasetReference.sourceConfigs(chart)
        .stream()
        .findFirst()
        .flatMap(sourceConfig -> ChartDatasetReference.getDatasetId(sourceConfig)
            .map(datasetStorage::getElementById)
            .map(DatasetMetadata::getMeasureName)
            .or(() -> ChartDatasetReference.getDatasetName(sourceConfig)))
        .orElse(null);
  }

  private String getChartName(DataExplorerWidgetModel chart) {
    if (chart == null || chart.getBaseAppearanceConfig() == null) {
      return chart != null ? chart.getElementId() : null;
    }

    Object widgetTitle = chart.getBaseAppearanceConfig().get("widgetTitle");
    return widgetTitle != null ? widgetTitle.toString() : chart.getElementId();
  }

  private Long getCreatedAt(DataExplorerWidgetModel chart) {
    return chart != null && chart.getMetadata() != null
        ? chart.getMetadata().getCreatedAtEpochMs()
        : null;
  }

  private Long getLastModified(DataExplorerWidgetModel chart) {
    return chart != null && chart.getMetadata() != null
        ? chart.getMetadata().getLastModifiedEpochMs()
        : null;
  }
}
