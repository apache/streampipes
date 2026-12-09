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

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Covers the default of {@link IDatasetMetadataApi#createOrUpdate(DatasetMetadata)} that implementations without
 * their own request fall back to.
 */
class DatasetMetadataApiDefaultCreateOrUpdateTest {

  private final ApiWithoutCreateOrUpdate api = new ApiWithoutCreateOrUpdate();

  @Test
  void createsTheDatasetAndReadsItBackByName() {
    var request = dataset("machine");
    var stored = dataset("machine");
    api.storedByName.put("machine", stored);

    assertSame(stored, api.createOrUpdate(request));

    assertEquals(List.of(request), api.created);
  }

  @Test
  void readsBackByTheTrimmedNameTheServerStored() {
    var stored = dataset("machine");
    api.storedByName.put("machine", stored);

    assertSame(stored, api.createOrUpdate(dataset(" machine ")));
  }

  @Test
  void failsIfTheDatasetCannotBeReadBack() {
    assertThrows(IllegalStateException.class, () -> api.createOrUpdate(dataset("machine")));
  }

  private static DatasetMetadata dataset(String name) {
    var dataset = new DatasetMetadata();
    dataset.setMeasureName(name);
    return dataset;
  }

  private static final class ApiWithoutCreateOrUpdate implements IDatasetMetadataApi {

    private final Map<String, DatasetMetadata> storedByName = new HashMap<>();
    private final List<DatasetMetadata> created = new ArrayList<>();

    @Override
    public Optional<DatasetMetadata> get(String id) {
      return Optional.empty();
    }

    @Override
    public Optional<DatasetMetadata> getByDatasetName(String datasetName) {
      return Optional.ofNullable(storedByName.get(datasetName));
    }

    @Override
    public List<DatasetMetadata> all() {
      return List.copyOf(storedByName.values());
    }

    @Override
    public void create(DatasetMetadata element) {
      created.add(element);
    }

    @Override
    public void delete(String elementId) {
    }

    @Override
    public void update(DatasetMetadata measure) {
    }
  }
}
