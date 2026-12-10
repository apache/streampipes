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

import org.apache.streampipes.manager.pipeline.update.ChartSchemaUpdateCoordinator;
import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.service.core.migrations.Migration;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Chart source configs referenced their dataset by name. This migration adds the element ID of the dataset to every
 * source config that has none. Source configs whose dataset no longer exists are left unchanged and do not trigger
 * the migration again.
 */
public class BindChartsToDatasetsMigration implements Migration {

  private static final Logger LOG = LoggerFactory.getLogger(BindChartsToDatasetsMigration.class);

  private final IChartStorage chartStorage;
  private final IDatasetMetadataStorage datasetStorage;
  private final ChartSchemaUpdateCoordinator chartReferences;

  public BindChartsToDatasetsMigration(IChartStorage chartStorage,
                                       IDatasetMetadataStorage datasetStorage) {
    this.chartStorage = chartStorage;
    this.datasetStorage = datasetStorage;
    this.chartReferences = new ChartSchemaUpdateCoordinator(chartStorage, datasetStorage);
  }

  @Override
  public boolean shouldExecute() {
    return chartStorage.findAll()
        .stream()
        .anyMatch(chart -> !findSourceConfigsToBind(chart).isEmpty());
  }

  @Override
  public void executeMigration() throws IOException {
    var failedCharts = new ArrayList<String>();
    for (var chart : chartStorage.findAll()) {
      var sourceConfigsToBind = findSourceConfigsToBind(chart);
      if (!sourceConfigsToBind.isEmpty()) {
        try {
          sourceConfigsToBind.forEach(sourceConfig -> findDatasetByName(sourceConfig)
              .ifPresent(dataset -> chartReferences.bindSourceConfig(sourceConfig, dataset)));
          chartStorage.updateElement(chart);
        } catch (RuntimeException e) {
          LOG.error("Could not bind chart {} to its datasets", chart.getElementId(), e);
          failedCharts.add(chart.getElementId());
        }
      }
    }
    if (!failedCharts.isEmpty()) {
      throw new IOException(
          "Could not bind the charts %s to their datasets; the migration is retried on the next start"
              .formatted(failedCharts));
    }
  }

  private List<Map<String, Object>> findSourceConfigsToBind(DataExplorerWidgetModel chart) {
    return ChartDatasetReference.sourceConfigs(chart)
        .stream()
        .filter(sourceConfig -> ChartDatasetReference.getDatasetId(sourceConfig).isEmpty())
        .filter(sourceConfig -> findDatasetByName(sourceConfig).isPresent())
        .toList();
  }

  private Optional<DatasetMetadata> findDatasetByName(Map<String, Object> sourceConfig) {
    return ChartDatasetReference.getDatasetName(sourceConfig).map(datasetStorage::getByMeasureName);
  }

  @Override
  public String getDescription() {
    return "Reference datasets in chart source configs by their element ID";
  }
}
