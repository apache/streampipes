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
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.DatasetSinkResolver;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class MeasurementUpdateUtils {

  private MeasurementUpdateUtils() {
  }

  public static Optional<DataSinkInvocation> getDatasetSinkById(Pipeline pipeline, String id) {
    return DatasetSinkBinding.datasetSinks(pipeline)
        .stream()
        .filter(storedSink -> Objects.equals(storedSink.getElementId(), id))
        .findFirst();
  }

  /**
   * Returns the datasets the dataset sinks of the pipeline write to.
   */
  public static List<DatasetMetadata> resolveDatasets(Pipeline pipeline, IDatasetMetadataStorage datasetStorage) {
    return DatasetSinkBinding.datasetSinks(pipeline)
        .stream()
        .map(sink -> DatasetSinkResolver.resolveDataset(sink, datasetStorage))
        .flatMap(Optional::stream)
        .toList();
  }

  /**
   * Returns the current name of the dataset a bound sink writes to, or the name configured in the sink if it is
   * not bound or its dataset no longer exists.
   */
  public static Optional<String> resolveDatasetName(DataSinkInvocation sink, IDatasetMetadataStorage datasetStorage) {
    return DatasetSinkBinding.getDatasetId(sink)
        .map(datasetStorage::getElementById)
        .map(DatasetMetadata::getMeasureName)
        .or(() -> DatasetSinkBinding.getDatasetName(sink));
  }
}
