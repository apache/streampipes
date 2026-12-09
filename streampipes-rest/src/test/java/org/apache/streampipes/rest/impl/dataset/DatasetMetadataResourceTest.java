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

package org.apache.streampipes.rest.impl.dataset;

import org.apache.streampipes.audit.api.AuditOutcome;
import org.apache.streampipes.audit.api.AuditService;
import org.apache.streampipes.audit.events.StandardAuditEvents;
import org.apache.streampipes.audit.events.dataset.DatasetAuditReporter;
import org.apache.streampipes.audit.events.dataset.DatasetRenamedDetails;
import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.management.DatasetNameValidator;
import org.apache.streampipes.model.client.user.UserAccount;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.monitoring.SpLogMessage;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.user.management.model.PrincipalUserDetails;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DatasetMetadataResourceTest {

  private static final String NAME = "machine-data";
  private static final String SID = "sid";

  private IDatasetMetadataManagement management;
  private DatasetMetadataResource resource;
  private AuditService auditService;
  private DatasetMetadata request;

  @BeforeEach
  void setUp() throws Exception {
    management = mock(IDatasetMetadataManagement.class);
    resource = mock(DatasetMetadataResource.class, CALLS_REAL_METHODS);
    setField(AbstractDatasetResource.class, "datasetMetadataManagement", management);
    auditService = mock(AuditService.class);
    setField(DatasetMetadataResource.class, "datasetAudit", new DatasetAuditReporter(auditService));

    request = new DatasetMetadata();
    request.setMeasureName(NAME);
    request.setElementId("id");
    when(management.createOrUpdateMeasurement(request, SID)).thenReturn(request);

    authenticate();
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void addDataLakeCreatesDatasetWhenNameIsUnused() {
    when(management.findExistingMeasure(request)).thenReturn(Optional.empty());

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertSame(request, response.getBody());
    verify(resource, never()).hasPermission(any(), any());
  }

  @Test
  void addDataLakeUpdatesExistingDatasetTheCallerMayWrite() {
    var stored = stored(NAME);
    when(management.findExistingMeasure(request)).thenReturn(Optional.of(stored));
    doReturn(true).when(resource).hasPermission(stored, "WRITE");

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(management).createOrUpdateMeasurement(request, SID);
  }

  @Test
  void addDataLakeRejectsExistingDatasetTheCallerMayNotWrite() {
    var stored = stored(NAME);
    when(management.findExistingMeasure(request)).thenReturn(Optional.of(stored));
    doReturn(false).when(resource).hasPermission(stored, "WRITE");

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    var body = assertInstanceOf(SpLogMessage.class, response.getBody());
    assertEquals("A dataset with the name 'machine-data' already exists.", body.getCause());
    verify(management, never()).createOrUpdateMeasurement(any(), any());
  }

  @Test
  void addDataLakeChecksPermissionOfDatasetResolvedById() {
    request.setMeasureName("other-name");
    var stored = stored(NAME);
    when(management.findExistingMeasure(request)).thenReturn(Optional.of(stored));
    doReturn(false).when(resource).hasPermission(stored, "WRITE");

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    verify(management, never()).createOrUpdateMeasurement(any(), any());
  }

  @Test
  void updateWithChangedNameRenamesTheDatasetAndReportsIt() {
    var stored = stored(NAME);
    request.setMeasureName(" new name ");
    request.setStorageName("client_table");
    when(management.getById("id")).thenReturn(stored);
    when(management.rename("id", " new name ")).thenReturn(stored("new name"));

    var response = resource.updateDatasetMetadata("id", request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    var order = inOrder(management);
    order.verify(management).rename("id", " new name ");
    order.verify(management).updateMeasurement(request);
    verify(auditService).record(
        eq(StandardAuditEvents.DATASET_RENAME), eq(AuditOutcome.SUCCEEDED), eq(SID), eq("id"),
        eq(new DatasetRenamedDetails(NAME, "new name")));
    verify(auditService).record(eq(StandardAuditEvents.DATASET_EDIT), any(), eq(SID), eq("id"), any());
  }

  @Test
  void updateWithUnchangedNameIsNotReportedAsRename() {
    when(management.getById("id")).thenReturn(stored(NAME));
    when(management.rename("id", NAME)).thenReturn(stored(NAME));

    var response = resource.updateDatasetMetadata("id", request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(management).updateMeasurement(request);
    verify(auditService, never()).record(eq(StandardAuditEvents.DATASET_RENAME), any(), any(), any(), any());
  }

  @Test
  void updatePassesTheDescriptionOfTheRequestToTheUpdate() {
    request.setDescription(" Sensor data of hall 3 ");
    when(management.getById("id")).thenReturn(stored(NAME));
    when(management.rename("id", NAME)).thenReturn(stored(NAME));

    var response = resource.updateDatasetMetadata("id", request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(management).updateMeasurement(argThat(measure -> " Sensor data of hall 3 ".equals(measure.getDescription())));
  }

  @Test
  void updateWithRejectedNameReturnsTheMessageAndStoresNothing() {
    request.setMeasureName("other");
    when(management.getById("id")).thenReturn(stored(NAME));
    when(management.rename("id", "other")).thenThrow(DatasetNameValidator.nameAlreadyExists("other"));

    var response = resource.updateDatasetMetadata("id", request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertEquals("A dataset with the name 'other' already exists.", response.getBody());
    verify(management, never()).updateMeasurement(any());
    verifyNoInteractions(auditService);
  }

  @Test
  void updateThatConflictsWithAnotherChangeIsReportedAsConflict() {
    when(management.getById("id")).thenReturn(stored(NAME));
    when(management.rename("id", NAME)).thenReturn(stored(NAME));
    doThrow(new StorageConflictException("conflict")).when(management).updateMeasurement(request);

    var response = resource.updateDatasetMetadata("id", request);

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
  }

  @Test
  void detailsUpdateIsAppliedInOneStepAndReportsTheRename() {
    when(management.getById("id")).thenReturn(stored(NAME));
    var updated = stored("new name");
    updated.setDescription("Hall 3");
    when(management.updateDetails("id", "new name", "Hall 3")).thenReturn(updated);

    var response = resource.updateDatasetDetails("id", new DatasetDetailsUpdate("new name", "Hall 3"));

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(management).updateDetails("id", "new name", "Hall 3");
    verify(management, never()).rename(any(), any());
    verify(management, never()).updateMeasurement(any());
    verify(auditService).record(
        eq(StandardAuditEvents.DATASET_RENAME), eq(AuditOutcome.SUCCEEDED), eq(SID), eq("id"),
        eq(new DatasetRenamedDetails(NAME, "new name")));
    verify(auditService).record(eq(StandardAuditEvents.DATASET_EDIT), any(), eq(SID), eq("id"), any());
  }

  @Test
  void detailsUpdateWithOnlyAChangedDescriptionIsReportedAsEditOnly() {
    when(management.getById("id")).thenReturn(stored(NAME));
    var updated = stored(NAME);
    updated.setDescription("Hall 3");
    when(management.updateDetails("id", null, "Hall 3")).thenReturn(updated);

    var response = resource.updateDatasetDetails("id", new DatasetDetailsUpdate(null, "Hall 3"));

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(auditService, never()).record(eq(StandardAuditEvents.DATASET_RENAME), any(), any(), any(), any());
    verify(auditService).record(eq(StandardAuditEvents.DATASET_EDIT), any(), eq(SID), eq("id"), any());
  }

  @Test
  void detailsUpdateThatChangesNothingIsNotReported() {
    var stored = stored(NAME);
    when(management.getById("id")).thenReturn(stored);
    when(management.updateDetails("id", NAME, null)).thenReturn(stored);

    var response = resource.updateDatasetDetails("id", new DatasetDetailsUpdate(NAME, null));

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verifyNoInteractions(auditService);
  }

  @Test
  void detailsUpdateOfUnknownDatasetIsNotFound() {
    var response = resource.updateDatasetDetails("id", new DatasetDetailsUpdate("new name", null));

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    verify(management, never()).updateDetails(any(), any(), any());
  }

  @Test
  void detailsUpdateWithRejectedNameReturnsTheMessage() {
    when(management.getById("id")).thenReturn(stored(NAME));
    when(management.updateDetails("id", "other", "Hall 3"))
        .thenThrow(DatasetNameValidator.nameAlreadyExists("other"));

    var response = resource.updateDatasetDetails("id", new DatasetDetailsUpdate("other", "Hall 3"));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertEquals("A dataset with the name 'other' already exists.", response.getBody());
    verifyNoInteractions(auditService);
  }

  @Test
  void detailsUpdateThatConflictsWithAnotherChangeIsReportedAsConflict() {
    when(management.getById("id")).thenReturn(stored(NAME));
    when(management.updateDetails("id", "new name", null)).thenThrow(new StorageConflictException("conflict"));

    var response = resource.updateDatasetDetails("id", new DatasetDetailsUpdate("new name", null));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    verifyNoInteractions(auditService);
  }

  private DatasetMetadata stored(String name) {
    var stored = new DatasetMetadata();
    stored.setElementId("id");
    stored.setMeasureName(name);
    return stored;
  }

  private void setField(Class<?> owner, String name, Object value) throws Exception {
    var field = owner.getDeclaredField(name);
    field.setAccessible(true);
    field.set(resource, value);
  }

  private static void authenticate() {
    var account = mock(UserAccount.class);
    when(account.getPrincipalId()).thenReturn(SID);
    PrincipalUserDetails<UserAccount> principal = mock();
    when(principal.getDetails()).thenReturn(account);
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
  }
}
