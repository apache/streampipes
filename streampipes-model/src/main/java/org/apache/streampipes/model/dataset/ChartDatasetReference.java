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

package org.apache.streampipes.model.dataset;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads and writes the dataset a chart source config refers to. Source configs are stored as loosely typed JSON:
 * they carry the element ID of the dataset and its name as display text. Which dataset a source config means is
 * decided by the dataset resolver of the resource management.
 */
public final class ChartDatasetReference {

  public static final String SOURCE_CONFIGS_KEY = "sourceConfigs";
  public static final String DATASET_ID_KEY = "datasetId";
  public static final String DATASET_NAME_KEY = "measureName";

  private ChartDatasetReference() {
  }

  @SuppressWarnings("unchecked")
  public static List<Map<String, Object>> sourceConfigs(DataExplorerWidgetModel chart) {
    if (chart.getDataConfig() != null && chart.getDataConfig().get(SOURCE_CONFIGS_KEY) instanceof List<?> configs) {
      return configs
          .stream()
          .filter(Map.class::isInstance)
          .map(config -> (Map<String, Object>) config)
          .toList();
    }
    return List.of();
  }

  public static Optional<String> getDatasetId(Map<String, Object> sourceConfig) {
    return text(sourceConfig, DATASET_ID_KEY).filter(id -> !id.isBlank());
  }

  public static Optional<String> getDatasetName(Map<String, Object> sourceConfig) {
    return text(sourceConfig, DATASET_NAME_KEY);
  }

  /**
   * Makes the source config refer to the dataset by ID and aligns its display text with the dataset name.
   */
  public static void setDataset(Map<String, Object> sourceConfig, DatasetMetadata dataset) {
    sourceConfig.put(DATASET_ID_KEY, dataset.getElementId());
    sourceConfig.put(DATASET_NAME_KEY, dataset.getMeasureName());
  }

  private static Optional<String> text(Map<String, Object> sourceConfig, String key) {
    return sourceConfig.get(key) instanceof String value ? Optional.of(value) : Optional.empty();
  }
}
