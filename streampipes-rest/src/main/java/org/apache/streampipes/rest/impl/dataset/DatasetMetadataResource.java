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
import org.apache.streampipes.dataexplorer.management.DataExplorerDispatcher;
import org.apache.streampipes.dataexplorer.management.DatasetNameValidator;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSummaryDto;
import org.apache.streampipes.model.monitoring.SpLogMessage;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/v4/datalake/measure")
public class DatasetMetadataResource extends AbstractDatasetResource {

  private final DatasetAuditReporter datasetAudit;
  private final SpResourceManager resourceManager;

  public DatasetMetadataResource(SpResourceManager resourceManager) {
    super(resourceManager);
    this.datasetAudit = new DatasetAuditReporter(resourceManager.getAuditService());
    this.resourceManager = resourceManager;
  }

  @GetMapping(path = "/summary", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority()")
  public ResourceSummaryDto<DatasetSummaryDto> getDatasetSummary() {
    return resourceManager.manageDataLakeMeasures().getSummary(getAuthentication());
  }

  @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<?> addDataLake(@RequestBody DatasetMetadata datasetMetadata) {
    try {
      var existingDataset = this.datasetMetadataManagement.findExistingMeasure(datasetMetadata);
      if (existingDataset.isPresent() && !hasPermission(existingDataset.get(), "WRITE")) {
        // Never update a dataset the caller may not write to, only report that the name is taken.
        throw DatasetNameValidator.nameAlreadyExists(existingDataset.get().getMeasureName());
      }
      DatasetMetadata result = this.datasetMetadataManagement.createOrUpdateMeasurement(
          datasetMetadata,
          getAuthenticatedUserSid()
      );
      if (existingDataset.isPresent()) {
        datasetAudit.edited(getAuthenticatedUserSid(), result.getElementId());
      } else {
        datasetAudit.created(getAuthenticatedUserSid(), result.getElementId());
      }
      return ok(result);
    } catch (RuntimeException e) {
      return badRequest(SpLogMessage.from(e));
    }
  }

  /**
   * Handles HTTP GET requests to retrieve the entry count of a specified
   * measurement.
   *
   * @param elementId The measurement id to return the count for.
   * @return The entry count of the measurement.
   */
  @Operation(
      summary = "Retrieve measurement count",
      description = "Retrieves the entry count for the specified measurement from the data lake."
  )
  @GetMapping(path = "{id}/count", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority() and hasPermission(#elementId, 'READ')")
  public ResponseEntity<?> getEntryCountOfMeasurement(
      @Parameter(description = "The measurement id to return the count for.")
      @PathVariable("id") String elementId,
      @Parameter(description = "The number of days from today where the count should start")
      @RequestParam(value = "daysBack", defaultValue = "-1") int daysBack) {
    var measure = this.datasetMetadataManagement.getById(elementId);
    if (Objects.isNull(measure)) {
      return notFound();
    }

    var allMeasurements = this.datasetMetadataManagement.getAllMeasurements();
    return ok(new DataExplorerDispatcher()
        .getDataExplorerManager()
        .getMeasurementCounter(
            allMeasurements,
            List.of(measure.getMeasureName()),
            daysBack)
        .countMeasurementSizes()
        .getOrDefault(measure.getMeasureName(), 0));
  }

  @GetMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority() and hasPermission(#elementId, 'READ')")
  public ResponseEntity<?> getDatasetMetadata(@PathVariable("id") String elementId) {
    var measure = this.datasetMetadataManagement.getById(elementId);
    if (Objects.nonNull(measure)) {
      return ok(measure);
    } else {
      return notFound();
    }
  }

  @GetMapping(path = "byName/{measureName}", produces = MediaType.APPLICATION_JSON_VALUE)
 @PreAuthorize("this.hasReadAuthority() and this.hasDatasetPermission(#measureName, 'READ')")
  public ResponseEntity<?> getDatasetMetadataName(@PathVariable("measureName") String measureName) {
    var measureOpt = resolveDataset(measureName);
    if (measureOpt.isPresent()) {
      return ok(measureOpt.get());
    } else {
      return notFound();
    }
  }

  /**
   * Updates the dataset. A changed name renames the dataset; the storage name cannot be changed.
   */
  @PutMapping(path = "{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
   @PreAuthorize("this.hasWriteAuthority() and hasPermission(#elementId, 'WRITE')")
  public ResponseEntity<?> updateDatasetMetadata(
      @PathVariable("id") String elementId,
      @RequestBody DatasetMetadata measure) {
    if (elementId.equals(measure.getElementId())) {
      try {
        var storedMeasure = this.datasetMetadataManagement.getById(elementId);
        if (storedMeasure == null) {
          return notFound();
        }
        var updatedMeasure = this.datasetMetadataManagement.renameAndUpdateMeasurement(measure);
        reportRename(storedMeasure, updatedMeasure);
        datasetAudit.edited(getAuthenticatedUserSid(), elementId);
        return ok();
      } catch (IllegalArgumentException e) {
        return badRequest(e.getMessage());
      } catch (StorageConflictException e) {
        return conflict();
      }
    }
    return badRequest();
  }

  /**
   * Changes the name and the description of the dataset without touching anything else that is stored for it. A
   * field that is missing in the request is left unchanged; a changed name renames the dataset.
   */
  @Operation(
      summary = "Update the name and description of a dataset",
      description = "Changes only the given fields. A changed name renames the dataset; a blank description "
          + "clears it.",
      tags = {"Datasets"}
  )
  @PatchMapping(path = "{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority() and hasPermission(#elementId, 'WRITE')")
  public ResponseEntity<?> updateDatasetDetails(
      @PathVariable("id") String elementId,
      @RequestBody DatasetDetailsUpdate details) {
    try {
      var storedMeasure = this.datasetMetadataManagement.getById(elementId);
      if (storedMeasure == null) {
        return notFound();
      }
      var updatedMeasure = this.datasetMetadataManagement.updateDetails(
          elementId, details.name(), details.description());
      reportChangedDetails(storedMeasure, updatedMeasure);
      return ok();
    } catch (IllegalArgumentException e) {
      return badRequest(e.getMessage());
    } catch (StorageConflictException e) {
      return conflict();
    }
  }

  private void reportChangedDetails(DatasetMetadata storedMeasure,
                                    DatasetMetadata updatedMeasure) {
    var renamed = reportRename(storedMeasure, updatedMeasure);
    if (renamed || !Objects.equals(storedMeasure.getDescription(), updatedMeasure.getDescription())) {
      datasetAudit.edited(getAuthenticatedUserSid(), updatedMeasure.getElementId());
    }
  }

  private boolean reportRename(DatasetMetadata storedMeasure,
                               DatasetMetadata updatedMeasure) {
    var renamed = !Objects.equals(storedMeasure.getMeasureName(), updatedMeasure.getMeasureName());
    if (renamed) {
      datasetAudit.renamed(
          getAuthenticatedUserSid(),
          updatedMeasure.getElementId(),
          storedMeasure.getMeasureName(),
          updatedMeasure.getMeasureName());
    }
    return renamed;
  }

  /**
   * The dataset was changed by someone else between reading and storing it.
   */
  private ResponseEntity<String> conflict() {
    return error("The dataset was changed in the meantime. Reload it and try again.", HttpStatus.CONFLICT.value());
  }

  @DeleteMapping(path = "{id}", produces = MediaType.APPLICATION_JSON_VALUE)
   @PreAuthorize("this.hasWriteAuthority() and hasPermission(#elementId, 'READ')")
  public ResponseEntity<?> deleteDatasetMetadata(@PathVariable("id") String elementId) {
    try {
      this.datasetMetadataManagement.deleteMeasurement(elementId);
      datasetAudit.deleted(getAuthenticatedUserSid(), elementId);
      return ok();
    } catch (IllegalArgumentException e) {
      return badRequest(e.getMessage());
    }
  }
}
