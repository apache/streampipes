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
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AddDatasetStorageNameMigrationTest {

  private IDatasetMetadataStorage storage;
  private AddDatasetStorageNameMigration migration;

  @BeforeEach
  void setUp() {
    storage = mock(IDatasetMetadataStorage.class);
    migration = new AddDatasetStorageNameMigration(storage);
  }

  @Test
  void setsStorageNameToMeasureNameWhereMissing() throws IOException {
    var legacy = dataset("Machine data", null);
    var migrated = dataset("renamed", "physical");
    when(storage.findAll()).thenReturn(List.of(legacy, migrated));

    assertTrue(migration.shouldExecute());
    migration.executeMigration();

    assertEquals("Machine data", legacy.getStorageName());
    assertEquals("physical", migrated.getStorageName());
    verify(storage).updateElement(legacy);
    verify(storage, never()).updateElement(migrated);
  }

  @Test
  void doesNotExecuteWhenAllDatasetsHaveStorageName() {
    when(storage.findAll()).thenReturn(List.of(dataset("renamed", "physical")));

    assertFalse(migration.shouldExecute());
  }

  @Test
  void doesNotExecuteWithoutDatasets() {
    when(storage.findAll()).thenReturn(List.of());

    assertFalse(migration.shouldExecute());
  }

  @Test
  void migratesRemainingDatasetsAndReportsFailure() {
    var failing = dataset("failing", null);
    var legacy = dataset("legacy", null);
    when(storage.findAll()).thenReturn(List.of(failing, legacy));
    doThrow(new IllegalStateException("conflict")).when(storage).updateElement(failing);

    var exception = assertThrows(IOException.class, migration::executeMigration);

    assertTrue(exception.getMessage().contains("failing"));
    assertFalse(exception.getMessage().contains("legacy"));
    verify(storage).updateElement(legacy);
    assertEquals("legacy", legacy.getStorageName());
  }

  @Test
  void isIdempotent() throws IOException {
    var legacy = dataset("legacy", null);
    when(storage.findAll()).thenReturn(List.of(legacy));

    migration.executeMigration();

    assertFalse(migration.shouldExecute());
    verify(storage).updateElement(any());
  }

  private DatasetMetadata dataset(String measureName, String storageName) {
    var dataset = new DatasetMetadata();
    dataset.setElementId("id-" + measureName);
    dataset.setMeasureName(measureName);
    dataset.setStorageName(storageName);
    return dataset;
  }
}
