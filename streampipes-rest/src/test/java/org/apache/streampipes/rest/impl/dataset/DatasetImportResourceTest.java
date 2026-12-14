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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.importer.CsvImportRequest;
import org.apache.streampipes.model.dataset.importer.CsvImportSchemaValidationRequest;
import org.apache.streampipes.model.dataset.importer.CsvImportTarget;
import org.apache.streampipes.model.dataset.importer.CsvImportTargetMode;
import org.apache.streampipes.rest.impl.dataset.importer.CsvDatasetImportService;
import org.apache.streampipes.rest.impl.dataset.importer.DatasetImportResource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatasetImportResourceTest {

  private CsvDatasetImportService importService;
  private DatasetImportResource resource;
  private DatasetMetadata dataset;
  private CsvImportRequest request;

  @BeforeEach
  void setUp() throws Exception {
    importService = mock(CsvDatasetImportService.class);
    resource = mock(DatasetImportResource.class, CALLS_REAL_METHODS);
    var field = DatasetImportResource.class.getDeclaredField("importService");
    field.setAccessible(true);
    field.set(resource, importService);

    dataset = new DatasetMetadata();
    dataset.setElementId("dataset-id");

    var target = new CsvImportTarget();
    target.setMode(CsvImportTargetMode.EXISTING);
    target.setDatasetId("dataset-id");
    request = new CsvImportRequest();
    request.setTarget(target);
    when(importService.findExistingTarget(target)).thenReturn(Optional.of(dataset));
  }

  @Test
  void importIntoADatasetTheCallerMayNotWriteIsForbidden() {
    doReturn(false).when(resource).hasPermission(dataset, "WRITE");

    assertEquals(HttpStatus.FORBIDDEN, resource.importData(request).getStatusCode());
    verify(importService, never()).startImportJob(any(), any());
  }

  @Test
  void schemaValidationAgainstADatasetTheCallerMayNotWriteIsForbidden() {
    doReturn(false).when(resource).hasPermission(dataset, "WRITE");
    var validationRequest = new CsvImportSchemaValidationRequest();
    validationRequest.setTarget(request.getTarget());

    assertEquals(HttpStatus.FORBIDDEN, resource.validateSchema(validationRequest).getStatusCode());
    verify(importService, never()).validateSchema(any());
  }
}
