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

import org.apache.streampipes.audit.events.dataset.DatasetAuditReporter;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowUpdate;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionException;
import org.apache.streampipes.dataexplorer.management.DatasetServices;
import org.apache.streampipes.dataexplorer.management.edit.DatasetEditService;
import org.apache.streampipes.dataexplorer.management.edit.DatasetReplaceRequest;
import org.apache.streampipes.model.message.Notifications;
import org.apache.streampipes.resource.management.SpResourceManager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Supplier;

/** Changes individual stored events of a dataset: single values, whole rows and text within one column. */
@RestController
@RequestMapping("/api/v4/datalake/measurements/{measurementId}/rows")
public class DatasetEditResource extends AbstractDatasetResource {

  private static final Logger LOG = LoggerFactory.getLogger(DatasetEditResource.class);
  private static final String WRITE_ACCESS = "this.hasWriteAuthority() and this.hasDatasetPermission(#measurementId, 'WRITE')";

  private static final String IGNORE_STORAGE_MISMATCH = "ignoreStorageMismatch";
  private static final String IGNORE_STORAGE_MISMATCH_DESCRIPTION =
      "make the change although the stored events do not match the schema of the dataset";

  private final DatasetEditService editService;
  private final DatasetAuditReporter datasetAudit;

  public DatasetEditResource(SpResourceManager resourceManager, DatasetServices services) {
    super(resourceManager);
    this.editService = services.edits();
    this.datasetAudit = new DatasetAuditReporter(resourceManager.getAuditService());
  }

  public record RowUpdatesRequest(List<DatasetRowUpdate> updates) {
  }

  public record RowDeletionsRequest(List<DatasetRowKey> keys) {
  }

  @GetMapping(path = "/capabilities", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority() and this.hasDatasetPermission(#measurementId, 'READ')")
  @Operation(summary = "Tells whether and how safely individual stored events of the dataset can be changed",
      tags = {"Data Lake"})
  public ResponseEntity<?> getCapabilities(@PathVariable("measurementId") String measurementId) {
    var dataset = requireDataset(measurementId);
    return execute("read edit capabilities", () -> editService.capabilities(dataset));
  }

  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(WRITE_ACCESS)
  @Operation(summary = "Overwrite measurement values of single stored events", tags = {"Data Lake"})
  public ResponseEntity<?> updateRows(@PathVariable("measurementId") String measurementId,
                                      @RequestBody RowUpdatesRequest request,
                                      @Parameter(in = ParameterIn.QUERY,
                                          description = IGNORE_STORAGE_MISMATCH_DESCRIPTION)
                                      @RequestParam(value = IGNORE_STORAGE_MISMATCH, defaultValue = "false")
                                      boolean ignoreStorageMismatch) {
    var dataset = requireDataset(measurementId);
    return execute("update rows", () -> {
      var result = editService.updateRows(dataset, request.updates(), ignoreStorageMismatch);
      datasetAudit.rowsUpdated(getAuthenticatedUserSid(), dataset.getElementId(), result.changedRows(),
          result.storageMismatchIgnored());
      return result;
    });
  }

  @PostMapping(path = "/delete", consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(WRITE_ACCESS)
  @Operation(summary = "Delete single stored events", tags = {"Data Lake"})
  public ResponseEntity<?> deleteRows(@PathVariable("measurementId") String measurementId,
                                      @RequestBody RowDeletionsRequest request,
                                      @Parameter(in = ParameterIn.QUERY,
                                          description = IGNORE_STORAGE_MISMATCH_DESCRIPTION)
                                      @RequestParam(value = IGNORE_STORAGE_MISMATCH, defaultValue = "false")
                                      boolean ignoreStorageMismatch) {
    var dataset = requireDataset(measurementId);
    return execute("delete rows", () -> {
      var result = editService.deleteRows(dataset, request.keys(), ignoreStorageMismatch);
      datasetAudit.rowsDeleted(getAuthenticatedUserSid(), dataset.getElementId(), result.changedRows(),
          result.storageMismatchIgnored());
      return result;
    });
  }

  @PostMapping(path = "/replace/preview", consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(WRITE_ACCESS)
  @Operation(summary = "Show what replacing text in a column would change", tags = {"Data Lake"})
  public ResponseEntity<?> previewReplace(@PathVariable("measurementId") String measurementId,
                                          @RequestBody DatasetReplaceRequest request) {
    var dataset = requireDataset(measurementId);
    return execute("preview replace", () -> editService.previewReplace(dataset, request));
  }

  @PostMapping(path = "/replace", consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(WRITE_ACCESS)
  @Operation(summary = "Replace text in the values of one column", tags = {"Data Lake"})
  public ResponseEntity<?> replace(@PathVariable("measurementId") String measurementId,
                                   @RequestBody DatasetReplaceRequest request,
                                   @Parameter(in = ParameterIn.QUERY,
                                       description = IGNORE_STORAGE_MISMATCH_DESCRIPTION)
                                   @RequestParam(value = IGNORE_STORAGE_MISMATCH, defaultValue = "false")
                                   boolean ignoreStorageMismatch) {
    var dataset = requireDataset(measurementId);
    return execute("replace", () -> {
      var result = editService.replace(dataset, request, ignoreStorageMismatch);
      datasetAudit.valuesReplaced(getAuthenticatedUserSid(), dataset.getElementId(), request.column(),
          result.changedRows(), result.storageMismatchIgnored());
      return result;
    });
  }

  private ResponseEntity<?> execute(String action, Supplier<Object> operation) {
    try {
      return ok(operation.get());
    } catch (IllegalArgumentException | UnsupportedOperationException e) {
      return badRequest(Notifications.error(e.getMessage()));
    } catch (QueryExecutionException e) {
      LOG.warn("Could not {} of a dataset", action, e);
      return serverError(Notifications.error(e.getMessage()));
    }
  }
}
