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
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The one place that decides which dataset an identifier or a reference means.
 * <p>
 * A dataset is referenced by its element ID and its name. The ID is authoritative. The name is used for a reference
 * without an ID and for a reference whose ID does not belong to any dataset, for example in a pipeline or chart
 * that was imported from another installation or whose dataset was deleted. Names of new datasets are trimmed when
 * they are created, so a name with surrounding whitespace refers to the dataset with the trimmed name unless a
 * dataset with exactly that name exists.
 */
public final class DatasetResolver {

  private final IDatasetMetadataStorage datasetStorage;

  public DatasetResolver(IDatasetMetadataStorage datasetStorage) {
    this.datasetStorage = datasetStorage;
  }

  /**
   * Resolves an identifier provided by a caller: the element ID of a dataset if one exists with it, otherwise the
   * current name of a dataset. A name can never be the element ID of another dataset, so this is unambiguous.
   */
  public Optional<DatasetMetadata> resolve(String identifier) {
    if (identifier == null) {
      return Optional.empty();
    }
    return byId(identifier).or(() -> Optional.ofNullable(datasetStorage.getByMeasureName(identifier)));
  }

  /**
   * Resolves a reference that consists of an optional dataset ID and an optional dataset name.
   */
  public Optional<DatasetMetadata> resolve(String datasetId, String datasetName) {
    return byId(datasetId).or(() -> byName(datasetName));
  }

  /**
   * Returns the dataset a dataset sink writes to.
   */
  public Optional<DatasetMetadata> resolve(DataSinkInvocation sink) {
    return resolve(
        DatasetSinkBinding.getDatasetId(sink).orElse(null),
        DatasetSinkBinding.getDatasetName(sink).orElse(null));
  }

  /**
   * Returns the current name of the dataset a reference is bound to, or the name the reference carries if it is not
   * bound or its dataset no longer exists.
   */
  public Optional<String> currentName(Optional<String> datasetId, Optional<String> datasetName) {
    return datasetId
        .flatMap(this::byId)
        .map(DatasetMetadata::getMeasureName)
        .or(() -> datasetName);
  }

  public Optional<String> currentName(DataSinkInvocation sink) {
    return currentName(DatasetSinkBinding.getDatasetId(sink), DatasetSinkBinding.getDatasetName(sink));
  }

  public Optional<String> currentName(Map<String, Object> chartSourceConfig) {
    return currentName(
        ChartDatasetReference.getDatasetId(chartSourceConfig),
        ChartDatasetReference.getDatasetName(chartSourceConfig));
  }

  /**
   * Tells whether a dataset sink writes to the dataset.
   */
  public boolean references(DataSinkInvocation sink, DatasetMetadata dataset) {
    return references(
        DatasetSinkBinding.getDatasetId(sink),
        DatasetSinkBinding.getDatasetName(sink),
        dataset,
        this::exists,
        this::nameExists);
  }

  /**
   * Tells whether a chart source config reads from the dataset.
   */
  public boolean references(Map<String, Object> chartSourceConfig, DatasetMetadata dataset) {
    return references(chartSourceConfig, dataset, this::exists, this::nameExists);
  }

  /**
   * Like {@link #references(Map, DatasetMetadata)} for callers that already loaded the datasets.
   *
   * @param datasetExists     tells whether a dataset with the given element ID exists
   * @param datasetNameExists tells whether a dataset with exactly the given name exists
   */
  public static boolean references(Map<String, Object> chartSourceConfig,
                                   DatasetMetadata dataset,
                                   Predicate<String> datasetExists,
                                   Predicate<String> datasetNameExists) {
    return references(
        ChartDatasetReference.getDatasetId(chartSourceConfig),
        ChartDatasetReference.getDatasetName(chartSourceConfig),
        dataset,
        datasetExists,
        datasetNameExists);
  }

  /**
   * A reference with the ID of the dataset references it. A reference with the ID of another existing dataset
   * does not, whatever its name. Every other reference is decided by its name as in
   * {@link #resolve(String, String)}: the exact name first, the trimmed name only if no dataset has the exact name.
   */
  private static boolean references(Optional<String> datasetId,
                                    Optional<String> datasetName,
                                    DatasetMetadata dataset,
                                    Predicate<String> datasetExists,
                                    Predicate<String> datasetNameExists) {
    if (datasetId.isPresent() && datasetId.get().equals(dataset.getElementId())) {
      return true;
    }
    if (datasetId.isPresent() && datasetExists.test(datasetId.get())) {
      return false;
    }
    return datasetName
        .map(name -> name.equals(dataset.getMeasureName())
            || (name.strip().equals(dataset.getMeasureName()) && !datasetNameExists.test(name)))
        .orElse(false);
  }

  private boolean nameExists(String datasetName) {
    return datasetStorage.getByMeasureName(datasetName) != null;
  }

  private boolean exists(String datasetId) {
    return byId(datasetId).isPresent();
  }

  private Optional<DatasetMetadata> byId(String datasetId) {
    return datasetId == null || datasetId.isBlank()
        ? Optional.empty()
        : Optional.ofNullable(datasetStorage.getElementById(datasetId));
  }

  private Optional<DatasetMetadata> byName(String datasetName) {
    if (datasetName == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(datasetStorage.getByMeasureName(datasetName))
        .or(() -> Optional.ofNullable(datasetStorage.getByMeasureName(datasetName.strip())));
  }
}
