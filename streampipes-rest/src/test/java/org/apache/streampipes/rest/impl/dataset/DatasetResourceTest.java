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

import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.SpQueryResult;
import org.apache.streampipes.rest.shared.exception.SpMessageException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataLakeResourceTest {

  private final IDatasetMetadataManagement management = mock(IDatasetMetadataManagement.class);
  private final DatasetQueryService queryManagement = mock(DatasetQueryService.class);

  @Test
  void storeDataToMeasurementRequiresWritePermissionForMeasurement() throws Exception {
    var method = DatasetResource.class.getMethod(
        "storeDataToMeasurement",
        String.class,
        SpQueryResult.class,
        boolean.class);

    var annotation = method.getAnnotation(PreAuthorize.class);

    assertEquals(
        "this.hasWriteAuthority() and this.hasDatasetPermission(#measureName, 'WRITE')",
        annotation.value());
  }

  @Test
  void getLatestEventsRequestsLatestTimestampsForDistinctMeasurements() throws Exception {
    var a = dataset("id-a", "a");
    var bb = dataset("id-bb", "bb");
    var broken = dataset("id-broken", "broken");
    when(queryManagement.getLatestTimestamps(List.of(a, bb, broken)))
        .thenReturn(Map.of("id-a", 1L, "id-bb", 2L, "id-broken", 0L));
    var resource = datasetResource(true);

    var response = resource.getLatestEvents(List.of("a", "bb", "a", "broken"));

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(Map.of("a", 1L, "bb", 2L, "broken", 0L), response.getBody());
    verify(queryManagement).getLatestTimestamps(List.of(a, bb, broken));
    verify(queryManagement, times(0)).query(any(DatasetMetadata.class), any(), any());
  }

  @Test
  void getLatestEventsKeysTheResponseByTheIdentifierTheCallerSent() throws Exception {
    var dataset = dataset("id-a", "a");
    when(queryManagement.getLatestTimestamps(List.of(dataset))).thenReturn(Map.of("id-a", 1L));
    var resource = datasetResource(true);

    var response = resource.getLatestEvents(List.of("a", "id-a"));

    assertEquals(Map.of("a", 1L, "id-a", 1L), response.getBody());
  }

  @Test
  void getLatestEventsRejectsUnauthorizedMeasurementBeforeQuerying() throws Exception {
    dataset("id-a", "a");
    var resource = datasetResource(false);

    var response = resource.getLatestEvents(List.of("a"));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertEquals("No read permission for measurement a", response.getBody());
    verify(queryManagement, times(0)).query(any(DatasetMetadata.class), any(), any());
    verify(queryManagement, times(0)).getLatestTimestamps(any());
  }

  @Test
  void getLatestEventsAnswersNotFoundForAnUnknownIdentifier() throws Exception {
    var resource = datasetResource(true);

    var exception = assertThrows(SpMessageException.class, () -> resource.getLatestEvents(List.of("former name")));

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
  }

  @Test
  void batchQueryResolvesTheMeasureNameEntryAsElementIdOrName() throws Exception {
    var dataset = dataset("id-a", "a");
    var result = new SpQueryResult();
    when(queryManagement.query(eq(dataset), any(), any())).thenReturn(result);
    var resource = datasetResource(true);

    var response = resource.getData(List.of(Map.of("measureName", "id-a"), Map.of("measureName", "a")));

    assertEquals(HttpStatus.OK, response.getStatusCode());
    var results = (List<?>) response.getBody();
    assertEquals(2, results.size());
    assertSame(result, results.get(0));
    verify(queryManagement, times(2)).query(eq(dataset), any(), any());
  }

  @Test
  void batchQueryChecksThePermissionOfTheResolvedDataset() throws Exception {
    dataset("id-a", "a");
    var resource = datasetResource(false);

    var response = resource.getData(List.of(Map.of("measureName", "id-a")));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertEquals("No read permission for measurement id-a", response.getBody());
    verify(queryManagement, never()).query(any(DatasetMetadata.class), any(), any());
  }

  @Test
  void permissionIsCheckedOnTheElementIdOfTheResolvedDataset() throws Exception {
    var dataset = dataset("id-a", "a");
    var resource = mock(DatasetResource.class, CALLS_REAL_METHODS);
    setField(resource, AbstractDatasetResource.class, "datasetMetadataManagement", management);
    doReturn(true).when(resource).hasPermission(dataset, "READ");

    assertEquals(true, resource.hasDatasetPermission("a", "READ"));
    assertEquals(true, resource.hasDatasetPermission("id-a", "READ"));
    assertEquals(true, resource.hasDatasetPermission("unknown", "READ"));
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    when(management.resolve(elementId)).thenReturn(Optional.of(dataset));
    when(management.resolve(name)).thenReturn(Optional.of(dataset));
    return dataset;
  }

  private DatasetResource datasetResource(boolean canRead) throws Exception {
    var resource = mock(DatasetResource.class, CALLS_REAL_METHODS);
    doReturn(canRead).when(resource).hasPermission(any(DatasetMetadata.class), eq("READ"));
    setField(resource, DatasetResource.class, "queryService", queryManagement);
    setField(resource, AbstractDatasetResource.class, "datasetMetadataManagement", management);
    return resource;
  }

  private static void setField(DatasetResource resource,
                               Class<?> owner,
                               String name,
                               Object value) throws Exception {
    Field field = owner.getDeclaredField(name);
    field.setAccessible(true);
    field.set(resource, value);
  }
}
