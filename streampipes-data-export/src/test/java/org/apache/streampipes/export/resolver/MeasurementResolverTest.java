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

package org.apache.streampipes.export.resolver;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeasurementResolverTest {

  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final MeasurementResolver resolver = new MeasurementResolver(datasetStorage);

  @Test
  void importedDatasetWithoutStorageNameGetsItsNameAsStorageName() throws JsonProcessingException {
    when(datasetStorage.findAll()).thenReturn(List.of());

    var imported = importDataset(dataset("imported-id", "machine", null));

    assertEquals("machine", imported.getStorageName());
    assertEquals("machine", imported.getMeasureName());
    assertEquals("imported-id", imported.getElementId());
  }

  @Test
  void importedDatasetKeepsItsStorageName() throws JsonProcessingException {
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("other-id", "robot", "robot_table")));

    assertEquals("machine_table", importDataset(dataset("imported-id", "renamed", "machine_table")).getStorageName());
  }

  @Test
  void storageNameUsedByAnotherDatasetIsReplacedByAFreeOne() throws JsonProcessingException {
    when(datasetStorage.findAll()).thenReturn(List.of(
        dataset("other-id", "robot", "machine"),
        dataset("another-id", "press", "machine_2")));

    assertEquals("machine_3", importDataset(dataset("imported-id", "machine", null)).getStorageName());
    assertEquals("machine_3", importDataset(dataset("imported-id", "renamed", "machine")).getStorageName());
  }

  @Test
  void datasetWithTheNameOfAnotherDatasetIsNotImported() {
    when(datasetStorage.findAll()).thenReturn(List.of(dataset("other-id", "machine", "machine")));

    assertThrows(
        StorageConflictException.class,
        () -> resolver.writeDocument(serialize(dataset("imported-id", "machine", "machine_table")), null));

    verify(datasetStorage, never()).persist(any());
  }

  /**
   * Packages exported before 0.99.0 name the dataset by its former model class.
   */
  @Test
  void importsDatasetOfPackageExportedBeforeRename() throws JsonProcessingException {
    when(datasetStorage.findAll()).thenReturn(List.of());
    var document = serialize(dataset("imported-id", "machine", null)).replace(
        DatasetMetadata.class.getName(), "org.apache.streampipes.model.datalake.DataLakeMeasure");

    assertEquals("machine", resolver.readDocument(document).getMeasureName());
    assertEquals("machine", importDocument(document).getMeasureName());
  }

  private DatasetMetadata importDataset(DatasetMetadata dataset) throws JsonProcessingException {
    return importDocument(serialize(dataset));
  }

  private DatasetMetadata importDocument(String document) throws JsonProcessingException {
    resolver.writeDocument(document, null);
    var captor = ArgumentCaptor.forClass(DatasetMetadata.class);
    verify(datasetStorage, atLeastOnce()).persist(captor.capture());
    return captor.getValue();
  }

  private String serialize(DatasetMetadata dataset) throws JsonProcessingException {
    return JacksonSerializer.getObjectMapper().writeValueAsString(dataset);
  }

  private DatasetMetadata dataset(String elementId, String name, String storageName) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    dataset.setStorageName(storageName);
    dataset.setTimestampField("s0::timestamp");
    return dataset;
  }
}
