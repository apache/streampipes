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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import java.util.Optional;

public final class DatasetSinkResolver {

  private DatasetSinkResolver() {
  }

  /**
   * Returns the dataset a sink writes to: the dataset it is bound to, otherwise the dataset with the name configured
   * in the sink. Names of new datasets are trimmed when they are created, so a name with surrounding whitespace
   * refers to the dataset with the trimmed name unless a dataset with exactly that name exists.
   */
  public static Optional<DatasetMetadata> resolveDataset(DataSinkInvocation sink,
                                                         IDatasetMetadataStorage datasetStorage) {
    return DatasetSinkBinding.getDatasetId(sink)
        .map(datasetStorage::getElementById)
        .or(() -> DatasetSinkBinding.getDatasetName(sink)
            .flatMap(name -> Optional.ofNullable(datasetStorage.getByMeasureName(name))
                .or(() -> Optional.ofNullable(datasetStorage.getByMeasureName(name.strip())))));
  }
}
