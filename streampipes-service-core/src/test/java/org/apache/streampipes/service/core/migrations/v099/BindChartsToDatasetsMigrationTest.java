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

package org.apache.streampipes.service.core.migrations.v099;

import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BindChartsToDatasetsMigrationTest {

  private final IChartStorage chartStorage = mock(IChartStorage.class);
  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final BindChartsToDatasetsMigration migration =
      new BindChartsToDatasetsMigration(chartStorage, datasetStorage);

  @BeforeEach
  void setUp() {
    var dataset = new DatasetMetadata();
    dataset.setElementId("machine-id");
    dataset.setMeasureName("machine");
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset);
  }

  @Test
  void bindsSourceConfigsWithoutDatasetIdToTheDatasetWithTheirName() throws IOException {
    var unbound = sourceConfig(null, "machine");
    var bound = sourceConfig("other-id", "machine");
    var chart = chart("chart-1", unbound, bound);
    var untouchedChart = chart("chart-2", sourceConfig("machine-id", "machine"));
    when(chartStorage.findAll()).thenReturn(List.of(chart, untouchedChart));

    assertTrue(migration.shouldExecute());
    migration.executeMigration();

    assertEquals("machine-id", unbound.get("datasetId"));
    assertEquals("machine", unbound.get("measureName"));
    assertEquals("other-id", bound.get("datasetId"));
    verify(chartStorage).updateElement(chart);
    verify(chartStorage, never()).updateElement(untouchedChart);
    assertFalse(migration.shouldExecute());
  }

  @Test
  void leavesSourceConfigsOfMissingDatasetsUnchangedAndDoesNotRunForThem() throws IOException {
    var orphaned = sourceConfig(null, "deleted dataset");
    when(chartStorage.findAll()).thenReturn(List.of(chart("chart-1", orphaned), new DataExplorerWidgetModel()));

    assertFalse(migration.shouldExecute());
    migration.executeMigration();

    assertFalse(orphaned.containsKey("datasetId"));
    verify(chartStorage, never()).updateElement(any());
  }

  @Test
  void migratesTheRemainingChartsAndFailsIfAChartCannotBeStored() {
    var failingChart = chart("chart-1", sourceConfig(null, "machine"));
    var chart = chart("chart-2", sourceConfig(null, "machine"));
    when(chartStorage.findAll()).thenReturn(List.of(failingChart, chart));
    doThrow(new IllegalStateException("conflict")).when(chartStorage).updateElement(failingChart);

    var exception = assertThrows(IOException.class, migration::executeMigration);

    assertTrue(exception.getMessage().contains("chart-1"));
    verify(chartStorage).updateElement(chart);
  }

  private DataExplorerWidgetModel chart(String elementId, Map<String, Object>... sourceConfigs) {
    var chart = new DataExplorerWidgetModel();
    chart.setElementId(elementId);
    chart.setDataConfig(Map.of("sourceConfigs", List.of(sourceConfigs)));
    return chart;
  }

  private Map<String, Object> sourceConfig(String datasetId, String name) {
    var sourceConfig = new HashMap<String, Object>();
    if (datasetId != null) {
      sourceConfig.put("datasetId", datasetId);
    }
    sourceConfig.put("measureName", name);
    return sourceConfig;
  }
}
