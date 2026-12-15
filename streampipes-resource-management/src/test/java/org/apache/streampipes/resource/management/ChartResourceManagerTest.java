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

import org.apache.streampipes.model.client.user.DefaultRole;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.user.IPermissionStorage;
import org.apache.streampipes.user.management.model.PrincipalUserDetails;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartResourceManagerTest {

  private final IChartStorage chartStorage = mock(IChartStorage.class);
  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private ChartResourceManager manager;

  @BeforeEach
  void setUp() {
    var permissionManager = mock(PermissionResourceManager.class);
    when(permissionManager.getDb()).thenReturn(mock(IPermissionStorage.class));
    manager = new ChartResourceManager(
        mock(DashboardResourceManager.class), chartStorage, datasetStorage, permissionManager,
        mock(ResourceDeletionManager.class));
    var dataset = new DatasetMetadata();
    dataset.setElementId("dataset-id");
    dataset.setMeasureName("renamed");
    when(datasetStorage.getElementById("dataset-id")).thenReturn(dataset);
  }

  @Test
  void summaryShowsTheCurrentNameOfTheReferencedDataset() {
    assertEquals("renamed", summaryDatasetName(chart("dataset-id", "old name")));
  }

  @Test
  void summaryShowsTheStoredNameIfTheSourceConfigHasNoDatasetId() {
    assertEquals("machine", summaryDatasetName(chart(null, "machine")));
  }

  @Test
  void summaryShowsTheStoredNameIfTheDatasetIdIsUnknown() {
    assertEquals("machine", summaryDatasetName(chart("unknown-id", "machine")));
  }

  @Test
  void summaryOfChartWithoutSourceConfigHasNoDatasetName() {
    assertEquals(null, summaryDatasetName(new DataExplorerWidgetModel()));
  }

  private String summaryDatasetName(DataExplorerWidgetModel chart) {
    when(chartStorage.findAll()).thenReturn(List.of(chart));
    return manager.getSummary(admin()).resources().get(0).datasetName();
  }

  private DataExplorerWidgetModel chart(String datasetId, String datasetName) {
    var sourceConfig = new HashMap<String, Object>();
    sourceConfig.put("datasetId", datasetId);
    sourceConfig.put("measureName", datasetName);
    var chart = new DataExplorerWidgetModel();
    chart.setElementId("chart-id");
    chart.setDataConfig(Map.of("sourceConfigs", List.of(sourceConfig)));
    return chart;
  }

  private Authentication admin() {
    var principal = mock(PrincipalUserDetails.class);
    doReturn(List.of(new SimpleGrantedAuthority(DefaultRole.Constants.ROLE_ADMIN_VALUE)))
        .when(principal).getAuthorities();
    return new UsernamePasswordAuthenticationToken(principal, null);
  }
}
