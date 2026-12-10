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

package org.apache.streampipes.manager.pipeline.update;

import org.apache.streampipes.model.connect.adapter.ChartSchemaUpdateInfo;
import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.DataExplorerWidgetHealthStatus;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.resource.management.DatasetResolver;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class ChartSchemaUpdateCoordinator implements DatasetReferrer {

  private static final String MEASURE = "measure";
  private static final String QUERY_CONFIG = "queryConfig";
  private static final String FIELDS = "fields";
  private static final String RUNTIME_NAME = "runtimeName";
  private static final String SELECTED = "selected";
  private static final String WIDGET_TITLE = "widgetTitle";
  private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
  };

  private final IChartStorage widgetStorage;
  private final IDatasetMetadataStorage datasetStorage;
  private final ObjectMapper objectMapper;

  public ChartSchemaUpdateCoordinator(IChartStorage widgetStorage,
                                      IDatasetMetadataStorage datasetStorage) {
    this.widgetStorage = widgetStorage;
    this.datasetStorage = datasetStorage;
    this.objectMapper = JacksonSerializer.getObjectMapper();
  }

  /**
   * Returns the charts that reference one of the datasets and select fields the updated schema no longer has.
   */
  public List<ChartSchemaUpdateInfo> checkChartMigrations(Collection<DatasetMetadata> datasets,
                                                          EventSchema updatedSchema) {
    return widgetStorage
        .findAll()
        .stream()
        .map(widget -> makeUpdateInfo(widget, datasets, updatedSchema))
        .flatMap(Optional::stream)
        .toList();
  }

  /**
   * Brings the charts that reference the dataset in line with its schema: their source configs are rewritten as in
   * {@link #updateDatasetReferences(DatasetMetadata)} and charts that select fields the schema no longer has are
   * marked as requiring attention.
   */
  public void updateCharts(DatasetMetadata dataset) {
    widgetStorage
        .findAll()
        .forEach(widget -> updateChart(widget, dataset, getMatchingSourceConfigs(widget, List.of(dataset)), true));
  }

  /**
   * Rewrites every source config that references the dataset: it is bound to the dataset ID, and its dataset name
   * and embedded dataset copy are replaced by the current ones. A source config without a dataset ID, or with the ID
   * of a dataset that no longer exists, is matched by its dataset name.
   */
  @Override
  public void updateDatasetReferences(DatasetMetadata dataset) {
    widgetStorage
        .findAll()
        .forEach(widget -> updateChart(widget, dataset, getMatchingSourceConfigs(widget, List.of(dataset)), false));
  }

  /**
   * Replaces the dataset name and embedded dataset copy of every source config that is bound to the ID of the
   * dataset. Source configs are never matched by name, so one that only happens to carry the name of the dataset is
   * left alone.
   */
  @Override
  public void updateBoundDatasetReferences(DatasetMetadata dataset) {
    var datasetId = Optional.of(dataset.getElementId());
    widgetStorage
        .findAll()
        .forEach(widget -> updateChart(
            widget,
            dataset,
            ChartDatasetReference.sourceConfigs(widget)
                .stream()
                .filter(sourceConfig -> ChartDatasetReference.getDatasetId(sourceConfig).equals(datasetId))
                .toList(),
            false));
  }

  private void updateChart(DataExplorerWidgetModel widget,
                           DatasetMetadata dataset,
                           List<Map<String, Object>> matchingSourceConfigs,
                           boolean checkSchema) {
    if (matchingSourceConfigs.isEmpty()) {
      return;
    }

    var updateInfo = checkSchema
        ? makeUpdateInfo(widget, List.of(dataset), dataset.getEventSchema())
        : Optional.<ChartSchemaUpdateInfo>empty();
    var sourceConfigChanged = matchingSourceConfigs
        .stream()
        .map(sourceConfig -> bindSourceConfig(sourceConfig, dataset))
        .reduce(false, Boolean::logicalOr);
    updateInfo.ifPresent(info -> {
      widget.setHealthStatus(DataExplorerWidgetHealthStatus.REQUIRES_ATTENTION);
      widget.setAffectedSchemaUpdateFields(info.getAffectedFields());
    });

    if (sourceConfigChanged || updateInfo.isPresent()) {
      widgetStorage.updateElement(widget);
    }
  }

  Optional<ChartSchemaUpdateInfo> makeUpdateInfo(DataExplorerWidgetModel widget,
                                                 Collection<DatasetMetadata> datasets,
                                                 EventSchema updatedSchema) {
    var matchingSourceConfigs = getMatchingSourceConfigs(widget, datasets);

    var affectedFields = matchingSourceConfigs
        .stream()
        .flatMap(sourceConfig -> findMissingSelectedFields(sourceConfig, updatedSchema).stream())
        .collect(Collectors.toCollection(LinkedHashSet::new));

    if (affectedFields.isEmpty()) {
      return Optional.empty();
    } else {
      var info = new ChartSchemaUpdateInfo();
      info.setChartId(widget.getElementId());
      info.setChartTitle(getChartTitle(widget));
      info.setMeasureName(matchingSourceConfigs.stream()
          .map(ChartDatasetReference::getDatasetName)
          .flatMap(Optional::stream)
          .findFirst()
          .orElse(null));
      info.setCanAutoMigrate(false);
      info.setAffectedFields(affectedFields.stream().toList());
      return Optional.of(info);
    }
  }

  private List<Map<String, Object>> getMatchingSourceConfigs(DataExplorerWidgetModel widget,
                                                             Collection<DatasetMetadata> datasets) {
    var resolver = new DatasetResolver(datasetStorage);
    return ChartDatasetReference.sourceConfigs(widget)
        .stream()
        .filter(sourceConfig -> datasets.stream().anyMatch(dataset -> resolver.references(sourceConfig, dataset)))
        .toList();
  }

  /**
   * Binds a source config to the dataset: it gets the dataset ID, the current dataset name and a current embedded
   * copy of the dataset.
   *
   * @return whether the source config changed
   */
  public boolean bindSourceConfig(Map<String, Object> sourceConfig,
                                  DatasetMetadata dataset) {
    var previousSourceConfig = new HashMap<>(sourceConfig);
    ChartDatasetReference.setDataset(sourceConfig, dataset);
    sourceConfig.put(MEASURE, objectMapper.convertValue(dataset, MAP_TYPE));
    return !previousSourceConfig.equals(sourceConfig);
  }

  private Set<String> findMissingSelectedFields(Map<String, Object> sourceConfig,
                                                EventSchema updatedSchema) {
    var updatedFieldNames = extractFieldNames(updatedSchema);
    return collectSelectedFields(sourceConfig)
        .stream()
        .filter(fieldName -> !updatedFieldNames.contains(fieldName))
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  private Set<String> extractFieldNames(EventSchema schema) {
    if (schema == null || schema.getEventProperties() == null) {
      return Set.of();
    }

    return schema
        .getEventProperties()
        .stream()
        .map(EventProperty::getRuntimeName)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
  }

  private Set<String> collectSelectedFields(Map<String, Object> sourceConfig) {
    var selectedFields = new LinkedHashSet<String>();
    var queryConfig = sourceConfig.get(QUERY_CONFIG);
    if (queryConfig instanceof Map<?, ?> queryConfigMap) {
      collectFieldConfigs(queryConfigMap.get(FIELDS), selectedFields);
    }
    return selectedFields;
  }

  private void collectFieldConfigs(Object fieldConfigs,
                                   Set<String> selectedFields) {
    if (fieldConfigs instanceof List<?> fields) {
      fields
          .stream()
          .filter(Map.class::isInstance)
          .map(Map.class::cast)
          .filter(field -> Boolean.TRUE.equals(field.get(SELECTED)))
          .map(field -> field.get(RUNTIME_NAME))
          .filter(String.class::isInstance)
          .map(String.class::cast)
          .forEach(selectedFields::add);
    }
  }

  private String getChartTitle(DataExplorerWidgetModel widget) {
    var baseAppearanceConfig = widget.getBaseAppearanceConfig();
    if (baseAppearanceConfig != null && baseAppearanceConfig.get(WIDGET_TITLE) instanceof String widgetTitle) {
      return widgetTitle;
    } else if (widget.getWidgetId() != null) {
      return widget.getWidgetId();
    } else {
      return widget.getElementId();
    }
  }

}
