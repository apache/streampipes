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

package org.apache.streampipes.client.api;

import org.apache.streampipes.model.dataset.DatasetMetadata;

import java.util.List;
import java.util.Optional;

public interface IDatasetMetadataApi extends CRUDApi<String, DatasetMetadata> {
  Optional<DatasetMetadata> get(String id);

  /**
   * Returns the dataset with the given current name. After a rename the dataset is no longer found by its previous
   * name; use {@link #get(String)} with the element ID for a reference that survives renames.
   */
  Optional<DatasetMetadata> getByDatasetName(String datasetName);

  @Override
  List<DatasetMetadata> all();

  @Override
  void create(DatasetMetadata element);

  /**
   * Creates the dataset or updates the schema of the existing one, like {@link #create(DatasetMetadata)}, and
   * returns the metadata as stored by the server, including the server-assigned element ID and storage name.
   * <p>
   * The default creates the dataset and reads it back by its name, which the server trims. Implementations should
   * override it with a request that returns the stored dataset directly.
   *
   * @throws IllegalStateException if the dataset cannot be read back
   */
  default DatasetMetadata createOrUpdate(DatasetMetadata element) {
    create(element);
    var name = element.getMeasureName();
    return getByDatasetName(name)
        .or(() -> name == null ? Optional.empty() : getByDatasetName(name.strip()))
        .orElseThrow(() -> new IllegalStateException(
            "The dataset '%s' was registered but could not be read back".formatted(name)));
  }

  @Override
  void delete(String elementId);

  /**
   * Updates the dataset with the element ID of the given metadata. A changed name renames the dataset; the storage
   * name is assigned by the server and cannot be changed.
   */
  @Override
  void update(DatasetMetadata measure);
}
