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

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartDatasetReferenceTest {

  private final DatasetMetadata dataset = dataset("dataset-id", "machine");

  @Test
  void referencesByIdEvenIfTheNameDiffers() {
    assertTrue(ChartDatasetReference.references(sourceConfig("dataset-id", "old name"), dataset, id -> true));
  }

  @Test
  void referencesByNameWithoutId() {
    assertTrue(ChartDatasetReference.references(sourceConfig(null, "machine"), dataset, id -> true));
    assertFalse(ChartDatasetReference.references(sourceConfig(null, "robot"), dataset, id -> true));
  }

  @Test
  void idOfAnotherExistingDatasetWinsOverTheName() {
    assertFalse(ChartDatasetReference.references(sourceConfig("other-id", "machine"), dataset, id -> true));
  }

  @Test
  void fallsBackToTheNameIfTheIdDoesNotBelongToAnyDataset() {
    assertTrue(ChartDatasetReference.references(sourceConfig("unknown-id", "machine"), dataset, id -> false));
  }

  @Test
  void setDatasetWritesIdAndName() {
    var sourceConfig = sourceConfig(null, "old name");

    ChartDatasetReference.setDataset(sourceConfig, dataset);

    assertEquals(Optional.of("dataset-id"), ChartDatasetReference.getDatasetId(sourceConfig));
    assertEquals(Optional.of("machine"), ChartDatasetReference.getDatasetName(sourceConfig));
  }

  @Test
  void sourceConfigsOfChartWithoutDataConfigAreEmpty() {
    var chart = new DataExplorerWidgetModel();
    chart.setDataConfig(null);
    assertEquals(List.of(), ChartDatasetReference.sourceConfigs(chart));

    chart.setDataConfig(Map.of("sourceConfigs", List.of(sourceConfig("dataset-id", "machine"), "broken")));
    assertEquals(1, ChartDatasetReference.sourceConfigs(chart).size());
  }

  private static Map<String, Object> sourceConfig(String datasetId, String name) {
    var sourceConfig = new HashMap<String, Object>();
    sourceConfig.put("datasetId", datasetId);
    sourceConfig.put("measureName", name);
    return sourceConfig;
  }

  private static DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
