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

import org.apache.streampipes.audit.api.AuditService;
import org.apache.streampipes.audit.events.dataset.DatasetAuditReporter;
import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.model.client.user.UserAccount;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.monitoring.SpLogMessage;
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
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatasetMetadataResourceTest {

  private static final String NAME = "machine-data";
  private static final String SID = "sid";

  private IDatasetMetadataManagement management;
  private DatasetMetadataResource resource;
  private DatasetMetadata request;

  @BeforeEach
  void setUp() throws Exception {
    management = mock(IDatasetMetadataManagement.class);
    resource = mock(DatasetMetadataResource.class, CALLS_REAL_METHODS);
    setField(AbstractDatasetResource.class, "datasetMetadataManagement", management);
    setField(DatasetMetadataResource.class, "datasetAudit", new DatasetAuditReporter(mock(AuditService.class)));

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
    when(management.getExistingMeasureByName(NAME)).thenReturn(Optional.empty());

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertSame(request, response.getBody());
    verify(resource, never()).checkPermissionByName(any(), any());
  }

  @Test
  void addDataLakeUpdatesExistingDatasetTheCallerMayWrite() {
    when(management.getExistingMeasureByName(NAME)).thenReturn(Optional.of(new DatasetMetadata()));
    doReturn(true).when(resource).checkPermissionByName(NAME, "WRITE");

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    verify(management).createOrUpdateMeasurement(request, SID);
  }

  @Test
  void addDataLakeRejectsExistingDatasetTheCallerMayNotWrite() {
    when(management.getExistingMeasureByName(NAME)).thenReturn(Optional.of(new DatasetMetadata()));
    doReturn(false).when(resource).checkPermissionByName(NAME, "WRITE");

    var response = resource.addDataLake(request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    var body = assertInstanceOf(SpLogMessage.class, response.getBody());
    assertEquals("A dataset with the name 'machine-data' already exists.", body.getCause());
    verify(management, never()).createOrUpdateMeasurement(any(), any());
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
