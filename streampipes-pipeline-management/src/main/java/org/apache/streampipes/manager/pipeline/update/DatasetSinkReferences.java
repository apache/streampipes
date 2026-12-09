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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.resource.management.DatasetSinkResolver;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Keeps the dataset sinks of stored pipelines in line with the dataset they write to.
 */
public class DatasetSinkReferences {

  private final IPipelineStorage pipelineStorage;
  private final IDatasetMetadataStorage datasetStorage;

  public DatasetSinkReferences(IPipelineStorage pipelineStorage,
                               IDatasetMetadataStorage datasetStorage) {
    this.pipelineStorage = pipelineStorage;
    this.datasetStorage = datasetStorage;
  }

  /**
   * Rewrites every dataset sink that writes to the dataset: it is bound to the dataset ID and its dataset name is
   * replaced by the current one. A sink without a binding, or with a binding to a dataset that no longer exists,
   * is matched by its dataset name. Only the stored pipelines change; a running sink keeps writing with the dataset
   * it loaded when it started.
   */
  public void updateDatasetReferences(DatasetMetadata dataset) {
    updateSinks(dataset, sink -> writesTo(sink, dataset));
  }

  /**
   * Replaces the dataset name of every dataset sink that is bound to the ID of the dataset. Sinks are never matched
   * by name, so a sink that only happens to carry the name of the dataset is left alone.
   */
  public void updateBoundDatasetReferences(DatasetMetadata dataset) {
    var datasetId = Optional.of(dataset.getElementId());
    updateSinks(dataset, sink -> DatasetSinkBinding.getDatasetId(sink).equals(datasetId));
  }

  private void updateSinks(DatasetMetadata dataset,
                           Predicate<DataSinkInvocation> referencesDataset) {
    pipelineStorage.findAll().forEach(pipeline -> {
      var sinkChanged = DatasetSinkBinding.datasetSinks(pipeline)
          .stream()
          .filter(referencesDataset)
          .map(sink -> writeDataset(sink, dataset))
          .reduce(false, Boolean::logicalOr);
      if (sinkChanged) {
        pipelineStorage.updateElement(pipeline);
      }
    });
  }

  private boolean writesTo(DataSinkInvocation sink, DatasetMetadata dataset) {
    return DatasetSinkResolver.resolveDataset(sink, datasetStorage)
        .map(resolved -> resolved.getElementId().equals(dataset.getElementId()))
        .orElse(false);
  }

  private boolean writeDataset(DataSinkInvocation sink, DatasetMetadata dataset) {
    var datasetId = Optional.of(dataset.getElementId());
    var datasetName = Optional.of(dataset.getMeasureName());
    if (DatasetSinkBinding.getDatasetId(sink).equals(datasetId)
        && DatasetSinkBinding.getDatasetName(sink).equals(datasetName)) {
      return false;
    }
    DatasetSinkBinding.setDatasetId(sink, dataset.getElementId());
    DatasetSinkBinding.setDatasetName(sink, dataset.getMeasureName());
    return true;
  }
}
