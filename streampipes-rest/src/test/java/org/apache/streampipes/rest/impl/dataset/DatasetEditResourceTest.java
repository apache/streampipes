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
import org.apache.streampipes.audit.events.dataset.DatasetRowsDeletedDetails;
import org.apache.streampipes.audit.events.dataset.DatasetRowsUpdatedDetails;
import org.apache.streampipes.audit.events.dataset.DatasetValuesReplacedDetails;
import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowUpdate;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionException;
import org.apache.streampipes.dataexplorer.management.edit.DatasetChangedRows;
import org.apache.streampipes.dataexplorer.management.edit.DatasetEditCapabilities;
import org.apache.streampipes.dataexplorer.management.edit.DatasetEditService;
import org.apache.streampipes.dataexplorer.management.edit.DatasetReplacePreview;
import org.apache.streampipes.dataexplorer.management.edit.DatasetReplaceRequest;
import org.apache.streampipes.model.client.user.UserAccount;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.rest.shared.exception.SpMessageException;
import org.apache.streampipes.user.management.model.PrincipalUserDetails;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DatasetEditResourceTest {

  private static final String SID = "sid";
  private static final String ID = "dataset-id";

  private final DatasetEditService editService = mock(DatasetEditService.class);
  private final AuditService auditService = mock(AuditService.class);
  private final IDatasetMetadataManagement management = mock(IDatasetMetadataManagement.class);
  private final DatasetMetadata dataset = new DatasetMetadata();
  private DatasetEditResource resource;

  @BeforeEach
  void setUp() throws Exception {
    resource = mock(DatasetEditResource.class, CALLS_REAL_METHODS);
    setField(AbstractDatasetResource.class, "datasetMetadataManagement", management);
    setField(DatasetEditResource.class, "editService", editService);
    setField(DatasetEditResource.class, "datasetAudit", new DatasetAuditReporter(auditService));
    dataset.setElementId(ID);
    when(management.resolve(ID)).thenReturn(Optional.of(dataset));

    var account = mock(UserAccount.class);
    when(account.getPrincipalId()).thenReturn(SID);
    PrincipalUserDetails<UserAccount> principal = mock();
    when(principal.getDetails()).thenReturn(account);
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void everyChangingEndpointRequiresWritePermissionOnTheDataset() {
    var guarded = Arrays.stream(DatasetEditResource.class.getDeclaredMethods())
        .filter(method -> method.isAnnotationPresent(PreAuthorize.class))
        .toList();
    assertEquals(5, guarded.size());
    for (var method : guarded) {
      var expression = method.getAnnotation(PreAuthorize.class).value();
      if (method.getName().equals("getCapabilities")) {
        assertEquals("this.hasReadAuthority() and this.hasDatasetPermission(#measurementId, 'READ')", expression);
      } else {
        assertEquals("this.hasWriteAuthority() and this.hasDatasetPermission(#measurementId, 'WRITE')", expression,
            method.getName());
      }
    }
  }

  @Test
  void updateDelegatesAndRecordsTheNumberOfRowsWithoutTheirValues() {
    var updates = List.of(new DatasetRowUpdate(new DatasetRowKey(1L, Map.of()), Map.of("temp", 1.0)));
    when(editService.updateRows(dataset, updates, false)).thenReturn(new DatasetChangedRows(1, false));

    var response = resource.updateRows(ID, new DatasetEditResource.RowUpdatesRequest(updates), false);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(new DatasetChangedRows(1, false), response.getBody());
    verify(auditService).record(StandardAuditEvents.DATASET_ROWS_UPDATE, AuditOutcome.SUCCEEDED, SID, ID,
        new DatasetRowsUpdatedDetails(1, false));
  }

  @Test
  void deletionDelegatesAndIsAudited() {
    var keys = List.of(new DatasetRowKey(1L, Map.of()), new DatasetRowKey(2L, Map.of()));
    when(editService.deleteRows(dataset, keys, false)).thenReturn(new DatasetChangedRows(2, false));

    var response = resource.deleteRows(ID, new DatasetEditResource.RowDeletionsRequest(keys), false);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(auditService).record(StandardAuditEvents.DATASET_ROWS_DELETE, AuditOutcome.SUCCEEDED, SID, ID,
        new DatasetRowsDeletedDetails(2, false));
  }

  @Test
  void changeDespiteMismatchingStorageNeedsTheExplicitRequestAndIsAuditedAsSuch() {
    var keys = List.of(new DatasetRowKey(1L, Map.of()));
    when(editService.deleteRows(dataset, keys, false)).thenThrow(new IllegalArgumentException("do not match"));
    when(editService.deleteRows(dataset, keys, true)).thenReturn(new DatasetChangedRows(1, true));

    var refused = resource.deleteRows(ID, new DatasetEditResource.RowDeletionsRequest(keys), false);
    assertEquals(HttpStatus.BAD_REQUEST, refused.getStatusCode());
    verifyNoInteractions(auditService);

    var response = resource.deleteRows(ID, new DatasetEditResource.RowDeletionsRequest(keys), true);
    assertEquals(new DatasetChangedRows(1, true), response.getBody());
    verify(auditService).record(StandardAuditEvents.DATASET_ROWS_DELETE, AuditOutcome.SUCCEEDED, SID, ID,
        new DatasetRowsDeletedDetails(1, true));
  }

  @Test
  void capabilitiesNameThePropertiesThatTheStorageHoldsDifferently() {
    var capabilities = new DatasetEditCapabilities(true, 1000, List.of("line"));
    when(editService.capabilities(dataset)).thenReturn(capabilities);
    assertEquals(capabilities, resource.getCapabilities(ID).getBody());
  }

  @Test
  void replaceIsAuditedWithColumnAndCountButPreviewIsNot() {
    var request = new DatasetReplaceRequest("state", "a", "b", false, true, null, null);
    when(editService.previewReplace(dataset, request))
        .thenReturn(new DatasetReplacePreview(3, false, false, List.of()));
    when(editService.replace(dataset, request, false)).thenReturn(new DatasetChangedRows(3, false));

    assertEquals(HttpStatus.OK, resource.previewReplace(ID, request).getStatusCode());
    verifyNoInteractions(auditService);

    var response = resource.replace(ID, request, false);
    assertEquals(new DatasetChangedRows(3, false), response.getBody());
    verify(auditService).record(StandardAuditEvents.DATASET_VALUES_REPLACE, AuditOutcome.SUCCEEDED, SID, ID,
        new DatasetValuesReplacedDetails("state", 3, false));
  }

  @Test
  void invalidRequestsAreBadRequestsAndNotAudited() {
    var keys = List.of(new DatasetRowKey(1L, Map.of("unknown", "x")));
    when(editService.deleteRows(dataset, keys, false)).thenThrow(new IllegalArgumentException("not a dimension"));
    var request = new DatasetReplaceRequest("state", "a", "b", false, true, null, null);
    when(editService.replace(dataset, request, false)).thenThrow(new UnsupportedOperationException("not supported"));

    var response = resource.deleteRows(ID, new DatasetEditResource.RowDeletionsRequest(keys), false);
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(HttpStatus.BAD_REQUEST, resource.replace(ID, request, false).getStatusCode());
    verifyNoInteractions(auditService);
  }

  @Test
  void storageFailuresAreServerErrorsAndNotAudited() {
    var updates = List.of(new DatasetRowUpdate(new DatasetRowKey(1L, Map.of()), Map.of("temp", 1.0)));
    when(editService.updateRows(dataset, updates, false))
        .thenThrow(new QueryExecutionException("field type conflict"));

    var response = resource.updateRows(ID, new DatasetEditResource.RowUpdatesRequest(updates), false);

    assertTrue(response.getStatusCode().is5xxServerError());
    verifyNoInteractions(auditService);
  }

  @Test
  void unknownDatasetIsNotFound() {
    when(management.resolve("gone")).thenReturn(Optional.empty());
    var error = assertThrows(SpMessageException.class,
        () -> resource.deleteRows("gone", new DatasetEditResource.RowDeletionsRequest(List.of()), false));
    assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    verifyNoInteractions(editService);
  }

  private void setField(Class<?> owner, String name, Object value) throws Exception {
    var field = owner.getDeclaredField(name);
    field.setAccessible(true);
    field.set(resource, value);
  }
}
