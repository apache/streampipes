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

import org.apache.streampipes.manager.pipeline.update.ChartSchemaUpdateCoordinator;
import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.export.AssetExportConfiguration;
import org.apache.streampipes.model.export.ExportItem;
import org.apache.streampipes.resource.management.ResourceDeletionManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.core.CRUDStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class ChartResolver extends AbstractResolver<DataExplorerWidgetModel> {

  private final CRUDStorage<DataExplorerWidgetModel> chartStorage;
  private final IDatasetMetadataStorage datasetStorage;
  private final ChartSchemaUpdateCoordinator chartSchemaUpdateCoordinator;

  public ChartResolver(SpResourceManager resourceManager) {
    this.chartStorage = resourceManager.manageCharts().getDb();
    this.datasetStorage = resourceManager.manageDataLakeMeasures().getDb();
    this.chartSchemaUpdateCoordinator =
        new ChartSchemaUpdateCoordinator(resourceManager.manageCharts().getDb(), datasetStorage);
  }

  @Override
  public DataExplorerWidgetModel findDocument(String resourceId) {
    return chartStorage.getElementById(resourceId);
  }

  @Override
  public DataExplorerWidgetModel modifyDocumentForExport(DataExplorerWidgetModel doc) {
    doc.setRev(null);
    return doc;
  }

  @Override
  public DataExplorerWidgetModel readDocument(String serializedDoc) throws JsonProcessingException {
    return JacksonSerializer.getObjectMapper(Map.of(
      DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true
    )).readValue(serializedDoc, DataExplorerWidgetModel.class);
  }

  @Override
  public ExportItem convert(DataExplorerWidgetModel document) {
    return new ExportItem(
        document.getElementId(),
        document.getBaseAppearanceConfig().get("widgetTitle").toString(), true
    );
  }

  @Override
  public void writeDocument(String document, AssetExportConfiguration config) throws JsonProcessingException {
    var chart = deserializeDocument(document);
    chartStorage.persist(chart);
    bindToLocalDatasets(chart);
  }

  /**
   * A chart from another installation references datasets by element IDs that are unknown here. If a dataset with
   * the referenced name exists, the chart is bound to that dataset. A dataset that is imported with the same package
   * keeps its ID, so its charts need no change.
   */
  private void bindToLocalDatasets(DataExplorerWidgetModel chart) {
    ChartDatasetReference.sourceConfigs(chart)
        .stream()
        .filter(sourceConfig -> ChartDatasetReference.getDatasetId(sourceConfig)
            .map(datasetStorage::getElementById)
            .isEmpty())
        .map(ChartDatasetReference::getDatasetName)
        .flatMap(Optional::stream)
        .map(datasetStorage::getByMeasureName)
        .filter(Objects::nonNull)
        .forEach(chartSchemaUpdateCoordinator::updateDatasetReferences);
  }

  @Override
  public DataExplorerWidgetModel deserializeDocument(String document) throws JsonProcessingException {
    return this.defaultMapper.readValue(document, DataExplorerWidgetModel.class);
  }

  @Override
  public void deleteDocument(String document, ResourceDeletionManager resourceDeletionManager) throws JsonProcessingException {
    var chart = readDocument(document);
    var resourceId = chart.getElementId();
    resourceDeletionManager.delete(chartStorage, resourceId);
  }

}
