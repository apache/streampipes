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

import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import java.util.Optional;

public final class DatasetSinkRetargeting {

  private DatasetSinkRetargeting() {
  }

  /**
   * A user who edits the dataset name of a sink wants the sink to write to the dataset with that name. The binding
   * is therefore removed from every dataset sink of the updated pipeline whose name differs from the name of the
   * same sink in the stored pipeline. Comparing with the stored name, not with the current dataset name, keeps the
   * binding of a sink whose stored name is outdated.
   */
  public static void unbindRetargetedSinks(Pipeline storedPipeline, Pipeline updatedPipeline) {
    DatasetSinkBinding.datasetSinks(updatedPipeline)
        .stream()
        .filter(updatedSink -> MeasurementUpdateUtils.getDatasetSinkById(storedPipeline, updatedSink.getElementId())
            .map(storedSink -> !hasSameDatasetName(storedSink, updatedSink))
            .orElse(false))
        .forEach(DatasetSinkBinding::clearDatasetId);
  }

  /**
   * A new pipeline has no stored sinks to compare with, for example the copy of a pipeline. A copied sink keeps its
   * binding and writes to the same dataset, unless its name was edited before saving and therefore differs from the
   * current name of the dataset it is bound to. A binding to an unknown dataset is kept; it is resolved when the
   * pipeline is started.
   */
  public static void unbindRetargetedSinks(Pipeline newPipeline, IDatasetMetadataStorage datasetStorage) {
    DatasetSinkBinding.datasetSinks(newPipeline)
        .stream()
        .filter(sink -> DatasetSinkBinding.getDatasetId(sink)
            .map(datasetStorage::getElementById)
            .map(dataset -> !DatasetSinkBinding.getDatasetName(sink).equals(Optional.of(dataset.getMeasureName())))
            .orElse(false))
        .forEach(DatasetSinkBinding::clearDatasetId);
  }

  private static boolean hasSameDatasetName(DataSinkInvocation storedSink, DataSinkInvocation updatedSink) {
    return DatasetSinkBinding.getDatasetName(storedSink).equals(DatasetSinkBinding.getDatasetName(updatedSink));
  }
}
