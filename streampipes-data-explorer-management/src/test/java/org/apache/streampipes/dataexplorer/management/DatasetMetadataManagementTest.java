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

package org.apache.streampipes.dataexplorer.management;

import org.apache.streampipes.dataexplorer.api.IDataExplorerManager;
import org.apache.streampipes.manager.permission.DatasetPermissionManager;
import org.apache.streampipes.manager.pipeline.update.ChartSchemaUpdateCoordinator;
import org.apache.streampipes.manager.pipeline.update.DatasetSinkReferences;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetMetadataSchemaUpdateStrategy;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.resource.management.ResourceDeletionManager;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.user.IPermissionStorage;
import org.apache.streampipes.test.generator.EventPropertyPrimitiveTestBuilder;
import org.apache.streampipes.test.generator.EventSchemaTestBuilder;
import org.apache.streampipes.vocabulary.XSD;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class DatasetMetadataManagementTest {
  public static final String NEW_PROPERTY = "newProperty";
  public static final String OLD_PROPERTY = "oldProperty";

  private IDatasetMetadataStorage dataLakeStorageMock;
  private DatasetPermissionManager permissionManagerMock;
  private ChartSchemaUpdateCoordinator chartSchemaUpdateCoordinator;
  private DatasetSinkReferences sinkReferences;
  private IDataExplorerManager dataExplorerManager;

  @BeforeEach
  public void setUp() {
    dataLakeStorageMock = mock(IDatasetMetadataStorage.class);
    IPermissionStorage permissionStorageMock = mock(IPermissionStorage.class);
    this.permissionManagerMock = new DatasetPermissionManager(permissionStorageMock);
    this.chartSchemaUpdateCoordinator = mock(ChartSchemaUpdateCoordinator.class);
    this.sinkReferences = mock(DatasetSinkReferences.class);
    this.dataExplorerManager = mock(IDataExplorerManager.class);
    when(dataExplorerManager.createStorageName(any()))
        .thenAnswer(invocation -> invocation.<String>getArgument(0).replace(" ", "_"));
  }

  @Test
  void deletionByIdUsesResourceDeletionManager() {
    var deletionManager = mock(ResourceDeletionManager.class);
    var management = new DatasetMetadataManagement(
        dataLakeStorageMock, permissionManagerMock, chartSchemaUpdateCoordinator, sinkReferences, deletionManager,
        dataExplorerManager);
    when(dataLakeStorageMock.getElementById("dataset-1")).thenReturn(new DatasetMetadata());

    management.deleteMeasurement("dataset-1");

    verify(deletionManager).delete(dataLakeStorageMock, "dataset-1");
  }

  @Test
  public void createMeasurementThatNotExisted() {
    var schemaManagement = new DatasetMetadataManagement(
        dataLakeStorageMock,
        permissionManagerMock,
        chartSchemaUpdateCoordinator,
        sinkReferences,
        mock(ResourceDeletionManager.class),
        dataExplorerManager
    );

    var oldMeasure = getSampleMeasure(
        DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA,
        List.of()
    );
    var resultingMeasure = schemaManagement.createOrUpdateMeasurement(oldMeasure,null);

    assertEquals(oldMeasure.getMeasureName(), resultingMeasure.getMeasureName());
    verify(dataLakeStorageMock, Mockito.times(1))
        .persist(any());
  }


  @Test
  public void createMeasurementWithUpdateStrategy() {

    var oldMeasure = getSampleMeasure(
        DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA,
        List.of(
            getEventProperty(OLD_PROPERTY, XSD.STRING)
        )
    );

    when(dataLakeStorageMock.getByMeasureName(oldMeasure.getMeasureName())).thenReturn(oldMeasure);
    when(dataLakeStorageMock.getElementById(any())).thenReturn(oldMeasure);
    var schemaManagement = new DatasetMetadataManagement(
        dataLakeStorageMock,
        permissionManagerMock,
        chartSchemaUpdateCoordinator,
        sinkReferences,
        mock(ResourceDeletionManager.class),
        dataExplorerManager
    );

    var newMeasure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);

    var resultMeasure = schemaManagement.createOrUpdateMeasurement(newMeasure,null);

    assertEquals(newMeasure.getMeasureName(), resultMeasure.getMeasureName());
    verify(dataLakeStorageMock, Mockito.times(1))
        .updateElement(any());
    assertFalse(containsPropertyWithName(resultMeasure, OLD_PROPERTY));
    assertTrue(containsPropertyWithName(resultMeasure, NEW_PROPERTY));

  }


  @Test
  public void createMeasurementWithExtendSchemaStrategy() {

    var oldMeasure = getSampleMeasure(
        DatasetMetadataSchemaUpdateStrategy.EXTEND_EXISTING_SCHEMA,
        List.of(
            getEventProperty(OLD_PROPERTY, XSD.STRING)
        )
    );
    when(dataLakeStorageMock.getByMeasureName(oldMeasure.getMeasureName())).thenReturn(oldMeasure);
    when(dataLakeStorageMock.getElementById(any())).thenReturn(oldMeasure);
    var schemaManagement = new DatasetMetadataManagement(
        dataLakeStorageMock,
        permissionManagerMock,
        chartSchemaUpdateCoordinator,
        sinkReferences,
        mock(ResourceDeletionManager.class),
        dataExplorerManager
    );
    var newMeasure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.EXTEND_EXISTING_SCHEMA);

    var resultMeasure = schemaManagement.createOrUpdateMeasurement(newMeasure,null);

    assertEquals(newMeasure.getMeasureName(), resultMeasure.getMeasureName());
    verify(dataLakeStorageMock, Mockito.times(1)).updateElement(any());
    assertTrue(containsPropertyWithName(resultMeasure, OLD_PROPERTY));
    assertTrue(containsPropertyWithName(resultMeasure, NEW_PROPERTY));
  }


  @Test
  public void createMeasurementWithExtendSchemaStrategyAndDifferentPropertyTypes() {
    var oldMeasure = getSampleMeasure(
        DatasetMetadataSchemaUpdateStrategy.EXTEND_EXISTING_SCHEMA,
        List.of(
            getEventProperty(OLD_PROPERTY, XSD.STRING),
            getEventProperty(NEW_PROPERTY, XSD.INTEGER)
        )
    );

    when(dataLakeStorageMock.getByMeasureName(oldMeasure.getMeasureName())).thenReturn(oldMeasure);
    when(dataLakeStorageMock.getElementById(any())).thenReturn(oldMeasure);

    var schemaManagement = new DatasetMetadataManagement(
        dataLakeStorageMock,
        permissionManagerMock,
        chartSchemaUpdateCoordinator,
        sinkReferences,
        mock(ResourceDeletionManager.class),
        dataExplorerManager
    );

    var newMeasure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.EXTEND_EXISTING_SCHEMA);

    var exception = assertThrows(
        RuntimeException.class,
        () -> schemaManagement.createOrUpdateMeasurement(newMeasure, null)
    );

    assertEquals(
        "Can't save measurement with critical field changes: newProperty ("
            + XSD.INTEGER + " -> " + XSD.STRING + ")",
        exception.getMessage()
    );
  }

  @Test
  void newMeasurementGetsStorageNameFromBackend() {
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName("test measure");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("test measure", result.getMeasureName());
    assertEquals("test_measure", result.getStorageName());
  }

  @Test
  void newMeasurementGetsUniqueStorageName() {
    when(dataLakeStorageMock.findAll()).thenReturn(List.of(
        storedMeasure("id-1", "test_measure", "test_measure"),
        storedMeasure("id-2", "other", "test_measure_2"),
        new DatasetMetadata()));
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName("test measure");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("test measure", result.getMeasureName());
    assertEquals("test_measure_3", result.getStorageName());
  }

  @Test
  void concurrentlyCreatedMeasurementsGetDifferentStorageNames() throws Exception {
    var stored = new CopyOnWriteArrayList<DatasetMetadata>();
    // Lets two unguarded requests read the used storage names at the same moment. A guarded request reads alone
    // and goes on after the timeout.
    var bothReadUsedNames = new CyclicBarrier(2);
    when(dataLakeStorageMock.findAll()).thenAnswer(invocation -> {
      try {
        bothReadUsedNames.await(500, TimeUnit.MILLISECONDS);
      } catch (BrokenBarrierException | TimeoutException e) {
        // expected when the requests do not overlap
      }
      return List.copyOf(stored);
    });
    doAnswer(invocation -> {
      stored.add(invocation.getArgument(0));
      return null;
    }).when(dataLakeStorageMock).persist(any());
    var first = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    first.setMeasureName("line 1");
    var second = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    second.setMeasureName("line_1");

    try (var executor = Executors.newFixedThreadPool(2)) {
      var firstResult = executor.submit(() -> management().createOrUpdateMeasurement(first, null));
      var secondResult = executor.submit(() -> management().createOrUpdateMeasurement(second, null));

      assertEquals(
          Set.of("line_1", "line_1_2"),
          Set.of(firstResult.get().getStorageName(), secondResult.get().getStorageName()));
    }
  }

  @Test
  void newMeasurementIgnoresClientSuppliedStorageName() {
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setStorageName("clientValue");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("testMeasure", result.getStorageName());
  }

  @Test
  void existingMeasurementByNameKeepsStoredStorageName() {
    var stored = storedMeasure("id-1", "testMeasure", "physical");
    when(dataLakeStorageMock.getByMeasureName("testMeasure")).thenReturn(stored);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setStorageName("clientValue");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("id-1", result.getElementId());
    assertEquals("physical", result.getStorageName());
    verify(dataLakeStorageMock).updateElement(result);
    verify(dataLakeStorageMock, Mockito.never()).persist(any());
  }

  @Test
  void existingMeasurementIsResolvedByIdAndKeepsStoredNames() {
    var stored = storedMeasure("id-1", "stored name", "physical");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setElementId("id-1");
    measure.setMeasureName("incoming name");
    measure.setStorageName("clientValue");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("id-1", result.getElementId());
    assertEquals("stored name", result.getMeasureName());
    assertEquals("physical", result.getStorageName());
    verify(dataLakeStorageMock).updateElement(result);
    verify(dataLakeStorageMock, Mockito.never()).persist(any());
    verify(dataLakeStorageMock, Mockito.never()).getByMeasureName(any());
  }

  @Test
  void unknownIdFallsBackToName() {
    var stored = storedMeasure("id-1", "testMeasure", "physical");
    when(dataLakeStorageMock.getByMeasureName("testMeasure")).thenReturn(stored);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setElementId("unknown-id");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("id-1", result.getElementId());
    assertEquals("physical", result.getStorageName());
  }

  @Test
  void updateMeasurementKeepsStoredStorageName() {
    var stored = storedMeasure("id-1", "testMeasure", "physical");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setElementId("id-1");
    measure.setStorageName("clientValue");

    management().updateMeasurement(measure);

    assertEquals("physical", measure.getStorageName());
    verify(dataLakeStorageMock).updateElement(measure);
  }

  @Test
  void resolvesIdentifierAsElementIdFirst() {
    var byId = storedMeasure("id-1", "first", "first");
    var byName = storedMeasure("id-2", "id-1", "second");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(byId);
    when(dataLakeStorageMock.getByMeasureName("id-1")).thenReturn(byName);

    assertEquals(Optional.of(byId), management().resolve("id-1"));
  }

  @Test
  void resolvesIdentifierAsCurrentNameWhenItIsNoElementId() {
    var stored = storedMeasure("id-1", "machine data", "machine_data");
    when(dataLakeStorageMock.getByMeasureName("machine data")).thenReturn(stored);

    assertEquals(Optional.of(stored), management().resolve("machine data"));
  }

  @Test
  void unknownOrMissingIdentifierResolvesToNothing() {
    assertEquals(Optional.empty(), management().resolve("unknown"));
    assertEquals(Optional.empty(), management().resolve(null));
  }

  @Test
  void newMeasurementGetsTrimmedName() {
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName("  machine data ");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("machine data", result.getMeasureName());
    assertEquals("machine_data", result.getStorageName());
  }

  @Test
  void newMeasurementWithInvalidNameIsRejected() {
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName("a/b");

    var exception = assertThrows(
        InvalidDatasetNameException.class, () -> management().createOrUpdateMeasurement(measure, null));

    assertEquals(DatasetNameValidator.SLASH_IN_NAME, exception.getMessage());
    verify(dataLakeStorageMock, never()).persist(any());
  }

  @Test
  void existingMeasurementIsNotRevalidated() {
    var stored = storedMeasure("id-1", "a/b", "a_b");
    when(dataLakeStorageMock.getByMeasureName("a/b")).thenReturn(stored);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName("a/b");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("id-1", result.getElementId());
    assertEquals("a/b", result.getMeasureName());
  }

  @Test
  void untrimmedNameFindsTheExistingMeasurementWithTheTrimmedName() {
    var stored = storedMeasure("id-1", "machine", "machine");
    when(dataLakeStorageMock.getByMeasureName("machine")).thenReturn(stored);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName(" machine ");

    assertEquals(Optional.of(stored), management().findExistingMeasure(measure));

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("id-1", result.getElementId());
    verify(dataLakeStorageMock, never()).persist(any());
  }

  @Test
  void existingMeasurementWithUntrimmedNameIsFoundBeforeTheTrimmedOne() {
    var legacy = storedMeasure("id-1", " machine ", "machine");
    when(dataLakeStorageMock.getByMeasureName(" machine ")).thenReturn(legacy);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setMeasureName(" machine ");

    assertEquals(Optional.of(legacy), management().findExistingMeasure(measure));
  }

  @Test
  void renameBindsReferencesBeforeTheNameChangesAndUpdatesTheirNamesAfterwards() {
    var stored = storedMeasure("id-1", "old", "old_table");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    var renamed = management().rename("id-1", "  new name ");

    assertEquals("new name", renamed.getMeasureName());
    assertEquals("old_table", renamed.getStorageName());
    assertEquals("id-1", renamed.getElementId());
    assertEquals("old", stored.getMeasureName());
    var order = inOrder(chartSchemaUpdateCoordinator, sinkReferences, dataLakeStorageMock);
    order.verify(sinkReferences).updateDatasetReferences(stored);
    order.verify(chartSchemaUpdateCoordinator).updateDatasetReferences(stored);
    order.verify(dataLakeStorageMock).updateElement(renamed);
    order.verify(sinkReferences).updateBoundDatasetReferences(renamed);
    order.verify(chartSchemaUpdateCoordinator).updateBoundDatasetReferences(renamed);
  }

  @Test
  void renameNeverMatchesReferencesByTheNewName() {
    var stored = storedMeasure("id-1", "old", "old_table");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    var renamed = management().rename("id-1", "new");

    verify(sinkReferences, never()).updateDatasetReferences(renamed);
    verify(chartSchemaUpdateCoordinator, never()).updateDatasetReferences(renamed);
  }

  @Test
  void renameToTheCurrentNameChangesNothing() {
    var stored = storedMeasure("id-1", "machine", "machine");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    when(dataLakeStorageMock.getByMeasureName("machine")).thenReturn(stored);

    var renamed = management().rename("id-1", " machine ");

    assertEquals("machine", renamed.getMeasureName());
    verify(dataLakeStorageMock, never()).updateElement(any());
    verifyNoInteractions(chartSchemaUpdateCoordinator, sinkReferences);
  }

  @Test
  void renameToTheCurrentNameIsNotValidatedIfTheNameIsTheOwnId() {
    var stored = storedMeasure("machine", "machine", "machine");
    when(dataLakeStorageMock.getElementById("machine")).thenReturn(stored);
    when(dataLakeStorageMock.getByMeasureName("machine")).thenReturn(stored);

    assertEquals(stored, management().rename("machine", "machine"));
    assertEquals(stored, management().rename("machine", " machine "));
    assertRenameChangedNothing();
  }

  @Test
  void renameToTheCurrentNameIsNotValidatedIfTheNameBreaksTheRules() {
    var stored = storedMeasure("id-1", " line/1 ", "line_1");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    assertEquals(stored, management().rename("id-1", " line/1 "));
    assertRenameChangedNothing();
  }

  @Test
  void renameWithoutNameIsRejected() {
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(storedMeasure("id-1", "machine", "machine"));

    var exception = assertThrows(InvalidDatasetNameException.class, () -> management().rename("id-1", null));

    assertEquals(DatasetNameValidator.BLANK_NAME, exception.getMessage());
    assertRenameChangedNothing();
  }

  @Test
  void renameToTheNameOfAnotherDatasetIsRejected() {
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(storedMeasure("id-1", "machine", "machine"));
    when(dataLakeStorageMock.getByMeasureName("robot")).thenReturn(storedMeasure("id-2", "robot", "robot"));

    var exception = assertThrows(InvalidDatasetNameException.class, () -> management().rename("id-1", "robot"));

    assertEquals("A dataset with the name 'robot' already exists.", exception.getMessage());
    assertRenameChangedNothing();
  }

  @Test
  void renameIsCaseSensitive() {
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(storedMeasure("id-1", "machine", "machine"));

    assertEquals("Machine", management().rename("id-1", "Machine").getMeasureName());
  }

  @Test
  void renameToAnInvalidNameIsRejected() {
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(storedMeasure("id-1", "machine", "machine"));

    var exception = assertThrows(InvalidDatasetNameException.class, () -> management().rename("id-1", "a/b"));

    assertEquals(DatasetNameValidator.SLASH_IN_NAME, exception.getMessage());
    assertRenameChangedNothing();
  }

  @Test
  void renameOfDatasetWithoutStorageNameIsRefused() {
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(storedMeasure("id-1", "machine", null));

    var exception = assertThrows(IllegalArgumentException.class, () -> management().rename("id-1", "robot"));

    assertEquals(DatasetMetadataManagement.NO_STORAGE_NAME, exception.getMessage());
    assertRenameChangedNothing();
  }

  @Test
  void renameOfUnknownDatasetIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> management().rename("unknown", "robot"));
  }

  @Test
  void renameIsAbortedBeforeTheNameChangesIfReferencesCannotBeBound() {
    var stored = storedMeasure("id-1", "old", "old");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    doThrow(new IllegalStateException("storage down")).when(chartSchemaUpdateCoordinator).updateDatasetReferences(any());

    assertThrows(IllegalStateException.class, () -> management().rename("id-1", "new"));

    assertEquals("old", stored.getMeasureName());
    verify(dataLakeStorageMock, never()).updateElement(any());
  }

  @Test
  void renameIsKeptIfTheNamesInReferencesCannotBeUpdatedAfterwards() {
    var stored = storedMeasure("id-1", "old", "old");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    doThrow(new IllegalStateException("storage down")).when(sinkReferences).updateBoundDatasetReferences(any());

    var renamed = management().rename("id-1", "new");

    assertEquals("new", renamed.getMeasureName());
    verify(dataLakeStorageMock).updateElement(renamed);
  }

  @Test
  void updateKeepsTheStoredNameAndStorageName() {
    var stored = storedMeasure("id-1", "machine", "machine_table");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var update = storedMeasure("id-1", "other name", "other_table");

    management().updateMeasurement(update);

    assertEquals("machine", update.getMeasureName());
    assertEquals("machine_table", update.getStorageName());
    verify(dataLakeStorageMock).updateElement(update);
  }

  @Test
  void existingMeasurementKeepsStoredDescription() {
    var stored = storedMeasure("id-1", "testMeasure", "physical");
    stored.setDescription("Sensor data of hall 3");
    when(dataLakeStorageMock.getByMeasureName("testMeasure")).thenReturn(stored);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("Sensor data of hall 3", result.getDescription());
    verify(dataLakeStorageMock).updateElement(result);
  }

  @Test
  void existingMeasurementWithExtendSchemaStrategyKeepsStoredDescription() {
    var stored = storedMeasure("id-1", "testMeasure", "physical");
    stored.setDescription("Sensor data of hall 3");
    when(dataLakeStorageMock.getByMeasureName("testMeasure")).thenReturn(stored);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.EXTEND_EXISTING_SCHEMA);
    measure.setDescription("other");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("Sensor data of hall 3", result.getDescription());
  }

  @Test
  void newMeasurementKeepsTheTrimmedDescriptionOfTheCaller() {
    var measure = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    measure.setDescription("  set at creation ");

    var result = management().createOrUpdateMeasurement(measure, null);

    assertEquals("set at creation", result.getDescription());
  }

  @Test
  void updateSetsTheTrimmedDescription() {
    var stored = storedMeasure("id-1", "machine", "machine_table");
    stored.setDescription("old");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var update = storedMeasure("id-1", "machine", "machine_table");
    update.setDescription("  Sensor data of hall 3 ");

    management().updateMeasurement(update);

    assertEquals("Sensor data of hall 3", update.getDescription());
    verify(dataLakeStorageMock).updateElement(update);
  }

  @Test
  void updateWithBlankOrMissingDescriptionClearsIt() {
    var stored = storedMeasure("id-1", "machine", "machine_table");
    stored.setDescription("old");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var blank = storedMeasure("id-1", "machine", "machine_table");
    blank.setDescription("  ");
    var missing = storedMeasure("id-1", "machine", "machine_table");

    management().updateMeasurement(blank);
    management().updateMeasurement(missing);

    assertNull(blank.getDescription());
    assertNull(missing.getDescription());
  }

  @Test
  void detailsUpdateWithOnlyADescriptionKeepsEverythingElseAsStored() {
    var stored = storedMeasure("id-1", "machine", "machine_table");
    stored.setRev("3-c");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    var updated = management().updateDetails("id-1", null, "  Hall 3 ");

    assertEquals("Hall 3", updated.getDescription());
    assertEquals("machine", updated.getMeasureName());
    assertEquals("machine_table", updated.getStorageName());
    assertEquals("3-c", updated.getRev());
    assertEquals(stored.getEventSchema().getEventProperties(), updated.getEventSchema().getEventProperties());
    verify(dataLakeStorageMock).updateElement(updated);
    verifyNoInteractions(sinkReferences, chartSchemaUpdateCoordinator);
  }

  @Test
  void detailsUpdateStoresNameAndDescriptionInOneWrite() {
    var stored = storedMeasure("id-1", "old", "old_table");
    stored.setDescription("Hall 2");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    var updated = management().updateDetails("id-1", " new ", "Hall 3");

    assertEquals("new", updated.getMeasureName());
    assertEquals("Hall 3", updated.getDescription());
    verify(dataLakeStorageMock, times(1)).updateElement(any());
    verify(dataLakeStorageMock).updateElement(updated);
  }

  @Test
  void detailsUpdateWithRejectedNameStoresNothing() {
    var stored = storedMeasure("id-1", "old", "old_table");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    when(dataLakeStorageMock.getByMeasureName("robot")).thenReturn(storedMeasure("id-2", "robot", "robot"));

    assertThrows(InvalidDatasetNameException.class, () -> management().updateDetails("id-1", "robot", "Hall 3"));

    verify(dataLakeStorageMock, never()).updateElement(any());
  }

  @Test
  void detailsUpdateWithUnchangedOrMissingValuesStoresNothing() {
    var stored = storedMeasure("id-1", "machine", "machine_table");
    stored.setDescription("Hall 3");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    assertEquals(stored, management().updateDetails("id-1", " machine ", " Hall 3 "));
    assertEquals(stored, management().updateDetails("id-1", null, null));

    verify(dataLakeStorageMock, never()).updateElement(any());
  }

  @Test
  void detailsUpdateOfUnknownDatasetIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> management().updateDetails("unknown", null, "Hall 3"));
  }

  @Test
  void registeringAnExistingMeasurementDoesNotWaitForTheNameLock() throws Exception {
    var existing = storedMeasure("id-1", "testMeasure", "testMeasure");
    when(dataLakeStorageMock.getByMeasureName("testMeasure")).thenReturn(existing);
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(existing);
    var creationHoldsLock = new CountDownLatch(1);
    var releaseCreation = new CountDownLatch(1);
    // A creation that is stuck while it holds the lock.
    when(dataLakeStorageMock.findAll()).thenAnswer(invocation -> {
      creationHoldsLock.countDown();
      releaseCreation.await(10, TimeUnit.SECONDS);
      return List.of();
    });
    var created = getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA);
    created.setMeasureName("other");

    try (var executor = Executors.newFixedThreadPool(2)) {
      executor.submit(() -> management().createOrUpdateMeasurement(created, null));
      assertTrue(creationHoldsLock.await(5, TimeUnit.SECONDS));
      var registered = executor.submit(() -> management().createOrUpdateMeasurement(
          getNewMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA), null));

      try {
        assertEquals("id-1", registered.get(5, TimeUnit.SECONDS).getElementId());
      } finally {
        releaseCreation.countDown();
      }
    }
  }

  @Test
  void renameAndUpdateStoresTheNewNameAndTheRestOfTheMeasureInOneWrite() {
    var stored = storedMeasure("id-1", "old", "old_table");
    stored.setRev("3-c");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var request = storedMeasure("id-1", " new ", "client_table");
    request.setDescription(" Hall 3 ");

    var updated = management().renameAndUpdateMeasurement(request);

    assertEquals("new", updated.getMeasureName());
    assertEquals("Hall 3", updated.getDescription());
    assertEquals("old_table", updated.getStorageName());
    assertEquals("3-c", updated.getRev());
    verify(dataLakeStorageMock, times(1)).updateElement(any());
    verify(dataLakeStorageMock).updateElement(request);
    var order = inOrder(sinkReferences, dataLakeStorageMock);
    order.verify(sinkReferences).updateDatasetReferences(stored);
    order.verify(dataLakeStorageMock).updateElement(request);
    order.verify(sinkReferences).updateBoundDatasetReferences(request);
  }

  @Test
  void renameAndUpdateWithTheCurrentNameOnlyUpdates() {
    var stored = storedMeasure("id-1", "machine", "machine_table");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);
    var request = storedMeasure("id-1", " machine ", "client_table");

    var updated = management().renameAndUpdateMeasurement(request);

    assertEquals("machine", updated.getMeasureName());
    assertEquals("machine_table", updated.getStorageName());
    verify(dataLakeStorageMock).updateElement(request);
    verifyNoInteractions(sinkReferences, chartSchemaUpdateCoordinator);
  }

  @Test
  void renameAndUpdateWithRejectedNameStoresNothing() {
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(storedMeasure("id-1", "old", "old_table"));

    assertThrows(
        InvalidDatasetNameException.class,
        () -> management().renameAndUpdateMeasurement(storedMeasure("id-1", "a/b", "old_table")));

    verify(dataLakeStorageMock, never()).updateElement(any());
  }

  @Test
  void renameKeepsTheDescription() {
    var stored = storedMeasure("id-1", "old", "old_table");
    stored.setDescription("Sensor data of hall 3");
    when(dataLakeStorageMock.getElementById("id-1")).thenReturn(stored);

    var renamed = management().rename("id-1", "new");

    assertEquals("Sensor data of hall 3", renamed.getDescription());
  }

  @Test
  void newNameMustBeValidAndUnused() {
    when(dataLakeStorageMock.getByMeasureName("robot")).thenReturn(storedMeasure("id-2", "robot", "robot"));

    assertEquals("machine", management().validateNewName(" machine "));
    assertEquals(
        "A dataset with the name 'robot' already exists.",
        assertThrows(InvalidDatasetNameException.class, () -> management().validateNewName(" robot")).getMessage());
    assertEquals(
        DatasetNameValidator.BLANK_NAME,
        assertThrows(InvalidDatasetNameException.class, () -> management().validateNewName(" ")).getMessage());
  }

  private void assertRenameChangedNothing() {
    verify(dataLakeStorageMock, never()).updateElement(any());
    verifyNoInteractions(chartSchemaUpdateCoordinator, sinkReferences);
  }

  private DatasetMetadataManagement management() {
    return new DatasetMetadataManagement(
        dataLakeStorageMock,
        permissionManagerMock,
        chartSchemaUpdateCoordinator,
        sinkReferences,
        mock(ResourceDeletionManager.class),
        dataExplorerManager
    );
  }

  private DatasetMetadata storedMeasure(String elementId, String measureName, String storageName) {
    var measure = getSampleMeasure(DatasetMetadataSchemaUpdateStrategy.UPDATE_SCHEMA, List.of());
    measure.setElementId(elementId);
    measure.setMeasureName(measureName);
    measure.setStorageName(storageName);
    return measure;
  }

  private EventProperty getEventProperty(
      String runtimeName,
      URI runtimeType
  ) {
    return EventPropertyPrimitiveTestBuilder
        .create()
        .withRuntimeName(runtimeName)
        .withRuntimeType(runtimeType)
        .build();
  }

  private DatasetMetadata getNewMeasure(DatasetMetadataSchemaUpdateStrategy updateStrategy) {
    return getSampleMeasure(
        updateStrategy,
        List.of(getEventProperty(NEW_PROPERTY, XSD.STRING))
    );
  }

  private DatasetMetadata getSampleMeasure(
      DatasetMetadataSchemaUpdateStrategy updateStrategy,
      List<EventProperty> eventProperties
  ) {
    var measure = new DatasetMetadata();
    measure.setMeasureName("testMeasure");
    measure.setSchemaUpdateStrategy(updateStrategy);

    measure.setEventSchema(
        EventSchemaTestBuilder
            .create()
            .withEventProperties(
                eventProperties
            )
            .build()
    );

    return measure;
  }

  private boolean containsPropertyWithName(
      DatasetMetadata measure,
      String runtimeName
  ) {
    return measure
        .getEventSchema()
        .getEventProperties()
        .stream()
        .anyMatch(
            eventProperty -> eventProperty.getRuntimeName()
                                          .equals(runtimeName)
        );
  }
}
