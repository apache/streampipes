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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.service.core.migrations.Migration;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Datasets created before the storage name was introduced are stored in the time series storage under their
 * name. This migration records that name as storage name; no time series data is moved.
 */
public class AddDatasetStorageNameMigration implements Migration {

  private static final Logger LOG = LoggerFactory.getLogger(AddDatasetStorageNameMigration.class);

  private final IDatasetMetadataStorage datasetMetadataStorage;

  public AddDatasetStorageNameMigration(IDatasetMetadataStorage datasetMetadataStorage) {
    this.datasetMetadataStorage = datasetMetadataStorage;
  }

  @Override
  public boolean shouldExecute() {
    return !findDatasetsWithoutStorageName().isEmpty();
  }

  @Override
  public void executeMigration() throws IOException {
    var failedDatasets = new ArrayList<String>();
    for (var dataset : findDatasetsWithoutStorageName()) {
      try {
        dataset.setStorageName(dataset.getMeasureName());
        datasetMetadataStorage.updateElement(dataset);
      } catch (RuntimeException e) {
        LOG.error("Could not set the storage name of dataset '{}' ({})",
            dataset.getMeasureName(), dataset.getElementId(), e);
        failedDatasets.add(dataset.getMeasureName());
      }
    }
    if (!failedDatasets.isEmpty()) {
      throw new IOException(
          "Could not set the storage name of the datasets %s; the migration is retried on the next start"
              .formatted(failedDatasets));
    }
  }

  private List<DatasetMetadata> findDatasetsWithoutStorageName() {
    return datasetMetadataStorage.findAll()
        .stream()
        .filter(dataset -> dataset.getStorageName() == null && dataset.getMeasureName() != null)
        .toList();
  }

  @Override
  public String getDescription() {
    return "Set the storage name of existing datasets to their name";
  }
}
