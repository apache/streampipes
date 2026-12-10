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

package org.apache.streampipes.export.resolver;

import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.export.AssetExportConfiguration;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartResolverTest {

  private static final String LOCAL_ID = "local-id";
  private static final String NAME = "machine";

  private IChartStorage chartStorage;
  private IDatasetMetadataStorage datasetStorage;
  private ChartResolver resolver;

  @BeforeEach
  void setUp() {
    chartStorage = mock(IChartStorage.class);
    datasetStorage = mock(IDatasetMetadataStorage.class);
    var resourceManager = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    when(resourceManager.manageCharts().getDb()).thenReturn(chartStorage);
    when(resourceManager.manageDataLakeMeasures().getDb()).thenReturn(datasetStorage);
    resolver = new ChartResolver(resourceManager);

    var localDataset = new DatasetMetadata();
    localDataset.setElementId(LOCAL_ID);
    localDataset.setMeasureName(NAME);
    when(datasetStorage.getElementById(LOCAL_ID)).thenReturn(localDataset);
    when(datasetStorage.getByMeasureName(NAME)).thenReturn(localDataset);
  }

  @Test
  void importedChartWithUnknownDatasetIdIsBoundToTheLocalDatasetWithThatName() throws Exception {
    var storedChart = importChart(chart("id-of-another-installation", NAME));

    assertEquals(Optional.of(LOCAL_ID), datasetIdOf(storedChart));
    verify(chartStorage).updateElement(storedChart);
  }

  @Test
  void importedChartWithoutDatasetIdIsBoundToTheLocalDatasetWithThatName() throws Exception {
    var storedChart = importChart(chart(null, NAME));

    assertEquals(Optional.of(LOCAL_ID), datasetIdOf(storedChart));
  }

  @Test
  void importedChartKeepsADatasetIdThatExists() throws Exception {
    var storedChart = importChart(chart(LOCAL_ID, "outdated name"));

    assertEquals(Optional.of(LOCAL_ID), datasetIdOf(storedChart));
    verify(chartStorage, never()).updateElement(any());
  }

  @Test
  void importedChartIsLeftUnchangedIfNoDatasetHasItsName() throws Exception {
    var storedChart = importChart(chart("id-of-another-installation", "imported later"));

    assertEquals(Optional.of("id-of-another-installation"), datasetIdOf(storedChart));
    verify(chartStorage, never()).updateElement(any());
  }

  private DataExplorerWidgetModel importChart(DataExplorerWidgetModel chart) throws Exception {
    when(chartStorage.findAll()).thenReturn(List.of(chart));
    resolver.writeDocument(JacksonSerializer.getObjectMapper().writeValueAsString(chart),
        new AssetExportConfiguration());
    return chart;
  }

  private Optional<String> datasetIdOf(DataExplorerWidgetModel chart) {
    return ChartDatasetReference.getDatasetId(ChartDatasetReference.sourceConfigs(chart).get(0));
  }

  private DataExplorerWidgetModel chart(String datasetId, String datasetName) {
    var sourceConfig = new HashMap<String, Object>();
    sourceConfig.put(ChartDatasetReference.DATASET_ID_KEY, datasetId);
    sourceConfig.put(ChartDatasetReference.DATASET_NAME_KEY, datasetName);
    var chart = new DataExplorerWidgetModel();
    chart.setElementId("chart-1");
    chart.setDataConfig(new HashMap<>(Map.of(ChartDatasetReference.SOURCE_CONFIGS_KEY, List.of(sourceConfig))));
    return chart;
  }
}
