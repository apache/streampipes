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

package org.apache.streampipes.rest.impl.dataset;

import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.dataexplorer.management.DatasetServices;
import org.apache.streampipes.model.dashboard.DashboardItem;
import org.apache.streampipes.model.dashboard.DashboardModel;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.SpQueryResult;
import org.apache.streampipes.resource.management.DashboardResourceManager;
import org.apache.streampipes.resource.management.DatasetMetadataResourceManager;
import org.apache.streampipes.resource.management.PermissionResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.impl.dataset.KioskDashboardDataLakeResource.KioskDashboardDataQuery;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDashboardStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KioskDashboardDataLakeResourceTest {

  private final IChartStorage chartStorage = mock(IChartStorage.class);
  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final DatasetQueryService queryService = mock(DatasetQueryService.class);
  private final DatasetMetadata dataset = dataset("dataset-id", "renamed");
  private KioskDashboardDataLakeResource resource;

  @BeforeEach
  void setUp() {
    var dashboardItem = new DashboardItem();
    dashboardItem.setDataViewElementId("chart-id");
    var dashboard = new DashboardModel();
    dashboard.setWidgets(List.of(dashboardItem));
    var dashboardStorage = mock(IDashboardStorage.class);
    when(dashboardStorage.getElementById("dashboard-id")).thenReturn(dashboard);

    var dashboards = mock(DashboardResourceManager.class);
    when(dashboards.getDb()).thenReturn(dashboardStorage);
    var datasets = mock(DatasetMetadataResourceManager.class);
    when(datasets.getDb()).thenReturn(datasetStorage);
    var resourceManager = mock(SpResourceManager.class);
    when(resourceManager.manageDashboards()).thenReturn(dashboards);
    when(resourceManager.manageDataLakeMeasures()).thenReturn(datasets);
    when(resourceManager.managePermissions()).thenReturn(mock(PermissionResourceManager.class));

    when(datasetStorage.getElementById("dataset-id")).thenReturn(dataset);
    when(datasetStorage.getByMeasureName("renamed")).thenReturn(dataset);
    when(queryService.query(eq(dataset), any(), any())).thenReturn(new SpQueryResult());

    resource = new KioskDashboardDataLakeResource(
        chartStorage, resourceManager, new DatasetServices(queryService, null, null, null));
  }

  @Test
  void queriesTheDatasetOfTheWidgetByItsId() {
    storeChart("dataset-id", "old name");

    assertEquals(HttpStatus.OK, query("dataset-id").getStatusCode());
    verify(queryService).query(eq(dataset), any(), any());
  }

  @Test
  void queriesTheDatasetOfTheWidgetByItsCurrentName() {
    storeChart("dataset-id", "old name");

    assertEquals(HttpStatus.OK, query("renamed").getStatusCode());
  }

  @Test
  void queriesByNameIfTheSourceConfigHasNoOrAnUnknownDatasetId() {
    storeChart(null, "renamed");
    assertEquals(HttpStatus.OK, query("renamed").getStatusCode());

    storeChart("id-from-another-installation", "renamed");
    assertEquals(HttpStatus.OK, query("dataset-id").getStatusCode());
  }

  @Test
  void rejectsDatasetsTheWidgetDoesNotReference() {
    var other = dataset("other-id", "old name");
    when(datasetStorage.getElementById("other-id")).thenReturn(other);
    when(datasetStorage.getByMeasureName("old name")).thenReturn(other);
    storeChart("dataset-id", "old name");

    assertEquals(HttpStatus.BAD_REQUEST, query("other-id").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, query("old name").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, query("unknown").getStatusCode());
    verify(queryService, never()).query(any(), any(), any());
  }

  private ResponseEntity<?> query(String datasetIdentifier) {
    return resource.getData(
        "dashboard-id",
        List.of(new KioskDashboardDataQuery("chart-id", Map.of("measureName", datasetIdentifier))));
  }

  private void storeChart(String datasetId, String datasetName) {
    var sourceConfig = new HashMap<String, Object>();
    sourceConfig.put("datasetId", datasetId);
    sourceConfig.put("measureName", datasetName);
    var chart = new DataExplorerWidgetModel();
    chart.setDataConfig(Map.of("sourceConfigs", List.of(sourceConfig)));
    when(chartStorage.getElementById("chart-id")).thenReturn(chart);
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
