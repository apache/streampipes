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
import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.dataexplorer.export.ConfiguredOutputWriterFactory;
import org.apache.streampipes.dataexplorer.export.OutputFormat;
import org.apache.streampipes.dataexplorer.management.DatasetAdministrationService;
import org.apache.streampipes.dataexplorer.management.DatasetExportService;
import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.dataexplorer.management.DatasetServices;
import org.apache.streampipes.dataexplorer.param.RestQuerySpecMapper;
import org.apache.streampipes.export.DatasetExportManager;
import org.apache.streampipes.model.dataset.DataSeries;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.RetentionTimeConfig;
import org.apache.streampipes.model.dataset.SpQueryResult;
import org.apache.streampipes.model.dataset.param.ProvidedRestQueryParams;
import org.apache.streampipes.model.message.Notifications;
import org.apache.streampipes.model.monitoring.SpLogMessage;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.security.AuthConstants;
import org.apache.streampipes.rest.shared.exception.SpMessageException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_AGGREGATION_FUNCTION;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_AUTO_AGGREGATE;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_COLUMNS;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_COUNT_ONLY;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_CSV_DELIMITER;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_END_DATE;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_FILTER;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_FILTER_EXPRESSION;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_FORMAT;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_GROUP_BY;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_HEADER_COLUMN_NAME;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_LIMIT;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_MAXIMUM_AMOUNT_OF_EVENTS;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_MISSING_VALUE_BEHAVIOUR;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_OFFSET;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_ORDER;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_PAGE;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_START_DATE;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_TIME_INTERVAL;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_XLSX_START_ROW;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_XLSX_TEMPLATE_ID;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_XLSX_USE_TEMPLATE;
import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.SUPPORTED_PARAMS;

@RestController
@RequestMapping("/api/v4/datalake")
public class DatasetResource extends AbstractDatasetResource {

  private static final Logger LOG = LoggerFactory.getLogger(DatasetResource.class);
  private final DatasetQueryService queryService;
  private final DatasetExportManager datasetExportManager;
  private final DatasetAdministrationService administrationService;
  private final DatasetExportService exportService;
  private final ConfiguredOutputWriterFactory outputWriterFactory;
  private final DatasetAuditReporter datasetAudit;

  public DatasetResource(SpResourceManager resourceManager, DatasetServices services) {
    super(resourceManager);
    this.queryService = services.queries();
    this.administrationService = services.administration();
    this.exportService = services.exports();
    this.outputWriterFactory = new ConfiguredOutputWriterFactory(
        resourceManager.getFileMetadataStorage(),
        resourceManager.getCoreConfigurationStorage());
    this.datasetAudit = new DatasetAuditReporter(resourceManager.getAuditService());
    this.datasetExportManager = new DatasetExportManager(
        this.datasetMetadataManagement,
        services,
        resourceManager.getCoreConfigurationStorage(),
        resourceManager.getFileMetadataStorage());
  }

  @DeleteMapping(path = "/measurements/{measurementName}")
  @PreAuthorize("this.hasWriteAuthority() and this.hasDatasetPermission(#measurementName, 'WRITE')")
  @Operation(summary = "Remove data from a single measurement series with given id", tags = {
      "Data Lake" }, responses = {
          @ApiResponse(responseCode = "200", description = "Data from measurement series successfully removed"),
          @ApiResponse(responseCode = "400", description = "Measurement series with given id not found") })
  public ResponseEntity<?> deleteData(
      @Parameter(in = ParameterIn.PATH, description = "the name of the measurement series", required = true) @PathVariable("measurementName") String measurementName,
      @Parameter(in = ParameterIn.QUERY, description = "start date for slicing operation") @RequestParam(value = "startDate", required = false) Long startDate,
      @Parameter(in = ParameterIn.QUERY, description = "end date for slicing operation") @RequestParam(value = "endDate", required = false) Long endDate) {

    var dataset = resolveDataset(measurementName);
    if (dataset.isPresent() && this.administrationService.deleteData(dataset.get(), startDate, endDate)) {
      var datasetId = dataset.get().getElementId();
      if (startDate == null && endDate == null) {
        datasetAudit.dataTruncated(getAuthenticatedUserSid(), datasetId);
      } else {
        datasetAudit.dataDeleted(getAuthenticatedUserSid(), datasetId, startDate, endDate);
      }
      return ok(Notifications
          .success("Successfully deleted measure " + measurementName + " between " + startDate + " and " + endDate));
    } else {
      return ResponseEntity
          .status(HttpStatus.NOT_FOUND)
          .body("Given measurement could not be found");
    }
  }

  @DeleteMapping(path = "/measurements/{measurementID}/drop")
  @PreAuthorize("this.hasWriteAuthority() and this.hasDatasetPermission(#measurementID, 'WRITE')")
  @Operation(summary = "Drop a single measurement series with given id from Data Lake and "
      + "remove related event property", tags = {
          "Data Lake" }, responses = {
              @ApiResponse(responseCode = "200", description = "Measurement series successfully dropped from Data Lake"),
              @ApiResponse(responseCode = "400", description = "Measurement series with given id or related event property not found") })
  public ResponseEntity<?> dropMeasurementSeries(
      @Parameter(in = ParameterIn.PATH, description = "the id of the measurement series", required = true) @PathVariable("measurementID") String measurementID) {

    var dataset = resolveDataset(measurementID);

    if (dataset.isPresent() && this.administrationService.deleteData(dataset.get())) {
      var datasetId = dataset.get().getElementId();
      try {
        this.datasetMetadataManagement.deleteMeasurement(datasetId);
        datasetAudit.dropped(getAuthenticatedUserSid(), datasetId);
        return ok();
      } catch (IllegalArgumentException e) {
        return ResponseEntity
            .status(HttpStatus.NOT_FOUND)
            .body("Event property related to measurement series with given id not found.");
      }
    } else {
      return ResponseEntity
          .status(HttpStatus.NOT_FOUND)
          .body("Measurement series with given id not found.");
    }
  }
  
  @GetMapping(path = "/measurements", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get a list of all measurement series", tags = { "Data Lake" }, responses = {
      @ApiResponse(responseCode = "200", description = "array of stored measurement series", content = @Content(array = @ArraySchema(schema = @Schema(implementation = DatasetMetadata.class)))) })
   @PreAuthorize("this.hasReadAuthority()")
     @PostFilter("hasPermission(filterObject.elementId, 'READ')")
      public  List<DatasetMetadata> getAll() {
    List<DatasetMetadata> allMeasurements = this.datasetMetadataManagement.getAllMeasurements();
    return allMeasurements;
  }

  @GetMapping(path = "/measurements/{measurementId}/tags", produces = MediaType.APPLICATION_JSON_VALUE)
   @PreAuthorize("this.hasReadAuthority() and this.hasDatasetPermission(#measurementId, 'READ')")
  public ResponseEntity<Map<String, Object>> getTagValues(@PathVariable("measurementId") String measurementId,
      @RequestParam("fields") String fields) {
    Map<String, Object> tagValues = administrationService.dimensionValues(requireDataset(measurementId),
        fields == null || fields.isBlank() ? List.of() : java.util.Arrays.asList(fields.split(",")));
    return ok(tagValues);
  }

  @GetMapping(path = "/measurements/{measurementID}", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority() and this.hasDatasetPermission(#measurementID, 'READ')")
  @Operation(summary = "Get data from a single measurement series by a given id", tags = { "Data Lake" }, responses = {
      @ApiResponse(responseCode = "400", description = "Measurement series with given id and requested query specification not found"),
      @ApiResponse(responseCode = "200", description = "requested data", content = @Content(schema = @Schema(implementation = DataSeries.class))) })
  public ResponseEntity<?> getData(
      @Parameter(in = ParameterIn.PATH, description = "the id of the measurement series", required = true) @PathVariable("measurementID") String measurementID,
      @Parameter(in = ParameterIn.QUERY, description = "the columns to be selected (comma-separated)") @RequestParam(value = QP_COLUMNS, required = false) String columns,
      @Parameter(in = ParameterIn.QUERY, description = "start date for slicing operation") @RequestParam(value = QP_START_DATE, required = false) Long startDate,
      @Parameter(in = ParameterIn.QUERY, description = "end date for slicing operation") @RequestParam(value = QP_END_DATE, required = false) Long endDate,
      @Parameter(in = ParameterIn.QUERY, description = "page number for paging operation") @RequestParam(value = QP_PAGE, required = false) Integer page,
      @Parameter(in = ParameterIn.QUERY, description = "maximum number of retrieved query results") @RequestParam(value = QP_LIMIT, required = false) Integer limit,
      @Parameter(in = ParameterIn.QUERY, description = "offset") @RequestParam(value = QP_OFFSET, required = false) Integer offset,
      @Parameter(in = ParameterIn.QUERY, description = "grouping tags (comma-separated) for grouping operation") @RequestParam(value = QP_GROUP_BY, required = false) String groupBy,
      @Parameter(in = ParameterIn.QUERY, description = "ordering of retrieved query results (ASC or DESC - default is ASC)") @RequestParam(value = QP_ORDER, required = false) String order,
      @Parameter(in = ParameterIn.QUERY, description = "name of aggregation function used for grouping operation") @RequestParam(value = QP_AGGREGATION_FUNCTION, required = false) String aggregationFunction,
      @Parameter(in = ParameterIn.QUERY, description = "time interval for aggregation (e.g. 1m - one minute) for grouping operation") @RequestParam(value = QP_TIME_INTERVAL, required = false) String timeInterval,
      @Parameter(in = ParameterIn.QUERY, description = "only return the number of results") @RequestParam(value = QP_COUNT_ONLY, required = false) String countOnly,
      @Parameter(in = ParameterIn.QUERY, description = "auto-aggregate the number of results to avoid browser overload") @RequestParam(value = QP_AUTO_AGGREGATE, required = false) boolean autoAggregate,
      @Parameter(in = ParameterIn.QUERY, description = "filter conditions (a comma-separated list of filter conditions"
          + "such as [field,operator,condition])") @RequestParam(value = QP_FILTER, required = false) String filter,
      @Parameter(in = ParameterIn.QUERY, description = "JSON encoded nested filter expression") @RequestParam(value = QP_FILTER_EXPRESSION, required = false) String filterExpression,
      @Parameter(in = ParameterIn.QUERY, description = "missingValueBehaviour (ignore or empty)") @RequestParam(value = QP_MISSING_VALUE_BEHAVIOUR, required = false) String missingValueBehaviour,
      @Parameter(in = ParameterIn.QUERY, description = "the maximum amount of resulting events,"
          + "when too high the query status is set to TOO_MUCH_DATA") @RequestParam(value = QP_MAXIMUM_AMOUNT_OF_EVENTS, required = false) Integer maximumAmountOfResults,
      @RequestParam Map<String, String> queryParams) {

    if (!(checkProvidedQueryParams(queryParams))) {
      return badRequest();
    } else {
      var dataset = requireDataset(measurementID);
      ProvidedRestQueryParams sanitizedParams = populate(measurementID, queryParams);
      try {
        SpQueryResult result = executeQuery(dataset, sanitizedParams,
            isIgnoreMissingValues(missingValueBehaviour));
        return ok(result);
      } catch (RuntimeException e) {
        return badRequest(SpLogMessage.from(e));
      }
    }
  }

  @PostMapping(path = "/query", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority()")
  public ResponseEntity<?> getData(@RequestBody List<Map<String, String>> queryParams) {
    if (queryParams.stream().anyMatch(params -> !checkProvidedBatchQueryParams(params))) {
      return badRequest();
    }

    var unauthorizedMeasureName = queryParams.stream()
        .map(params -> params.get("measureName"))
        .filter(measureName -> !hasDatasetPermission(measureName, "READ"))
        .findFirst();
    if (unauthorizedMeasureName.isPresent()) {
      return badRequest(String.format("No read permission for measurement %s", unauthorizedMeasureName.get()));
    }

    var results = queryParams.stream()
        .map(params -> new ProvidedRestQueryParams(params.get("measureName"), params))
        .map(params -> executeQuery(requireDataset(params.getMeasurementId()), params,
            isIgnoreMissingValues(params.getAsString(QP_MISSING_VALUE_BEHAVIOUR))))
        .collect(Collectors.toList());

    return ok(results);
  }

  @PostMapping(
      path = "/measurements/latest-events",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority()")
  @Operation(summary = "Get the latest event timestamp for measurement series", tags = { "Data Lake" })
  public ResponseEntity<?> getLatestEvents(@RequestBody List<String> measurementNames) {
    if (measurementNames == null) {
      return badRequest();
    }

    var distinctMeasurementNames = measurementNames.stream()
        .distinct()
        .toList();

    var unauthorizedMeasureName = distinctMeasurementNames.stream()
        .filter(measureName -> !hasDatasetPermission(measureName, "READ"))
        .findFirst();
    if (unauthorizedMeasureName.isPresent()) {
      return badRequest(
          String.format("No read permission for measurement %s", unauthorizedMeasureName.get())
      );
    }

    var datasetsByIdentifier = new LinkedHashMap<String, DatasetMetadata>();
    distinctMeasurementNames.forEach(identifier -> datasetsByIdentifier.put(identifier, requireDataset(identifier)));
    var latestEventsByDatasetId = this.queryService.getLatestTimestamps(
        datasetsByIdentifier.values().stream().distinct().toList());

    // the response is keyed by the identifier the caller sent, which is an element ID or a name
    Map<String, Long> latestEvents = new LinkedHashMap<>();
    datasetsByIdentifier.forEach((identifier, dataset) ->
        latestEvents.put(identifier, latestEventsByDatasetId.getOrDefault(dataset.getElementId(), 0L)));

    return ok(latestEvents);
  }

  @GetMapping(path = "/measurements/{measurementID}/download", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
  @PreAuthorize("this.hasReadAuthority() and this.hasDatasetPermission(#measurementID, 'READ')")
  @Operation(summary = "Download data from a single measurement series by a given id", tags = {
      "Data Lake" }, responses = {
          @ApiResponse(responseCode = "400", description = "Measurement series with given id and requested query specification not found"),
          @ApiResponse(responseCode = "200", description = "requested data", content = @Content(schema = @Schema(implementation = DataSeries.class))) })
  public ResponseEntity<StreamingResponseBody> downloadData(
      @Parameter(in = ParameterIn.PATH, description = "the id of the measurement series", required = true) @PathVariable("measurementID") String measurementID,
      @Parameter(in = ParameterIn.QUERY, description = "the columns to be selected (comma-separated)") @RequestParam(value = QP_COLUMNS, required = false) String columns,
      @Parameter(in = ParameterIn.QUERY, description = "start date for slicing operation") @RequestParam(value = QP_START_DATE, required = false) Long startDate,
      @Parameter(in = ParameterIn.QUERY, description = "end date for slicing operation") @RequestParam(value = QP_END_DATE, required = false) Long endDate,
      @Parameter(in = ParameterIn.QUERY, description = "page number for paging operation") @RequestParam(value = QP_PAGE, required = false) Integer page,
      @Parameter(in = ParameterIn.QUERY, description = "maximum number of retrieved query results") @RequestParam(value = QP_LIMIT, required = false) Integer limit,
      @Parameter(in = ParameterIn.QUERY, description = "offset") @RequestParam(value = QP_OFFSET, required = false) Integer offset,
      @Parameter(in = ParameterIn.QUERY, description = "grouping tags (comma-separated) for grouping operation") @RequestParam(value = QP_GROUP_BY, required = false) String groupBy,
      @Parameter(in = ParameterIn.QUERY, description = "ordering of retrieved query results (ASC or DESC - default is ASC)") @RequestParam(value = QP_ORDER, required = false) String order,
      @Parameter(in = ParameterIn.QUERY, description = "name of aggregation function used for grouping operation") @RequestParam(value = QP_AGGREGATION_FUNCTION, required = false) String aggregationFunction,
      @Parameter(in = ParameterIn.QUERY, description = "time interval for aggregation (e.g. 1m - one minute) for grouping operation") @RequestParam(value = QP_TIME_INTERVAL, required = false) String timeInterval,
      @Parameter(in = ParameterIn.QUERY, description = "format specification (csv, json - default is csv) for data download") @RequestParam(value = QP_FORMAT, required = false) String format,
      @Parameter(in = ParameterIn.QUERY, description = "csv delimiter (comma or semicolon)") @RequestParam(value = QP_CSV_DELIMITER, required = false) String csvDelimiter,
      @Parameter(in = ParameterIn.QUERY, description = "missingValueBehaviour (ignore or empty)") @RequestParam(value = QP_MISSING_VALUE_BEHAVIOUR, required = false) String missingValueBehaviour,
      @Parameter(in = ParameterIn.QUERY, description = "filter conditions (a comma-separated list of filter conditions"
          + "such as [field,operator,condition])") @RequestParam(value = QP_FILTER, required = false) String filter,
      @Parameter(in = ParameterIn.QUERY, description = "JSON encoded nested filter expression") @RequestParam(value = QP_FILTER_EXPRESSION, required = false) String filterExpression,
      @Parameter(in = ParameterIn.QUERY, description = "Excel export with template") @RequestParam(value = QP_XLSX_USE_TEMPLATE, required = false) boolean useTemplate,
      @Parameter(in = ParameterIn.QUERY, description = "ID of the excel template file to use") @RequestParam(value = QP_XLSX_TEMPLATE_ID, required = false) String templateId,
      @Parameter(in = ParameterIn.QUERY, description = "The first row in the excel file where data should be written") @RequestParam(value = QP_XLSX_START_ROW, required = false) Integer startRow,
      @Parameter(in = ParameterIn.QUERY, description = "Use either label or key as the column header") @RequestParam(value = QP_HEADER_COLUMN_NAME, required = false) String headerColumnName,
      @RequestParam Map<String, String> queryParams) {

    if (!(checkProvidedQueryParams(queryParams))) {
      throw new SpMessageException(HttpStatus.BAD_REQUEST, Notifications.error("Wrong query parameters provided"));
    } else {
      ProvidedRestQueryParams sanitizedParams = populate(measurementID, queryParams);
      if (format == null) {
        format = "csv";
      }

      var outputFormat = OutputFormat.fromString(format);
      var specification = RestQuerySpecMapper.parse(sanitizedParams);
      var options = RestQuerySpecMapper.options(sanitizedParams, isIgnoreMissingValues(missingValueBehaviour));
      var dataset = requireDataset(measurementID);
      StreamingResponseBody streamingOutput = output -> exportService.export(
          dataset, specification, options,
          outputWriterFactory.getConfiguredWriter(dataset, outputFormat, sanitizedParams,
              options.ignoreMissingValues()), output);

      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
      headers.setContentDispositionFormData("attachment",
          "datalake." + outputFormat.toString().toLowerCase());

      return ResponseEntity.ok()
          .headers(headers)
          .body(streamingOutput);
    }
  }

  @PostMapping(path = "/measurements/{measureName}", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority() and this.hasDatasetPermission(#measureName, 'WRITE')")
  @Operation(summary = "Store a measurement series to a data lake with the given id", tags = {
      "Data Lake" }, responses = {
          @ApiResponse(responseCode = "400", description = "Can't store the given data to this data lake"),
          @ApiResponse(responseCode = "200", description = "Successfully stored data") })
  public ResponseEntity<?> storeDataToMeasurement(
      @PathVariable String measureName,
      @RequestBody SpQueryResult queryResult,
      @Parameter(in = ParameterIn.QUERY, description = "should not identical schemas be stored") @RequestParam(value = "ignoreSchemaMismatch", required = false) boolean ignoreSchemaMismatch) {
    var dataset = requireDataset(measureName);
    var dataWriter = new DatasetWriter(ignoreSchemaMismatch);
    try {
      dataWriter.writeData(dataset, queryResult);
    } catch (SpRuntimeException e) {
      LOG.warn("Could not store event", e);
      return badRequest(Notifications.error("Could not store event for measurement " + measureName, e.getMessage()));
    }
    return ok();
  }

  @DeleteMapping(path = "/measurements")
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "Remove all stored measurement series from Data Lake", tags = { "Data Lake" }, responses = {
      @ApiResponse(responseCode = "200", description = "All measurement series successfully removed") })
  public ResponseEntity<?> removeAll() {
    boolean isSuccess = this.administrationService.deleteAllData();
    if (isSuccess) {
      datasetAudit.allDataCleared(getAuthenticatedUserSid());
    }
    return ResponseEntity.ok(isSuccess);
  }

  private boolean checkProvidedQueryParams(Map<String, String> providedParams) {
    return SUPPORTED_PARAMS.containsAll(providedParams.keySet());
  }

  private boolean checkProvidedBatchQueryParams(Map<String, String> providedParams) {
    return providedParams.containsKey("measureName")
        && providedParams.keySet().stream()
            .allMatch(param -> param.equals("measureName") || SUPPORTED_PARAMS.contains(param));
  }

  @PostMapping(path = "/{elementId}/cleanup", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "Sets the retention mechanism for a certain measurement", tags = { "Data Lake" }, responses = {
      @ApiResponse(responseCode = "400", description = "Can't store the given data to this data lake"),
      @ApiResponse(responseCode = "200", description = "Successfully stored data") })
  public ResponseEntity<?> setDataLakeRetention(
      @PathVariable String elementId,
      @RequestBody RetentionTimeConfig retention) {
    var measure = this.datasetMetadataManagement.getById(elementId);
    measure.setRetentionTime(retention);
    try {
      this.datasetMetadataManagement.updateMeasurement(measure);
      datasetAudit.retentionConfigured(getAuthenticatedUserSid(), elementId);
    } catch (IllegalArgumentException e) {
      return badRequest(e.getMessage());
    }

    return ok();
  }

  @DeleteMapping(path = "/{elementId}/cleanup")
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  public ResponseEntity<?> deleteDataLakeRetention(@PathVariable String elementId) {
    var measure = this.datasetMetadataManagement.getById(elementId);
    measure.deleteRetentionTime();
    try {
      this.datasetMetadataManagement.updateMeasurement(measure);
      datasetAudit.retentionRemoved(getAuthenticatedUserSid(), elementId);
    } catch (IllegalArgumentException e) {
      return badRequest(e.getMessage());
    }
    return ok();
  }

  @PostMapping(path = "/{elementId}/runSyncNow")
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "Runs the retention mechanism for a certain measurement", tags = { "Data Lake" }, responses = {
      @ApiResponse(responseCode = "200", description = "Successfully stored data") })
  public ResponseEntity<?> runDataLakeRetentionNow(
      @PathVariable String elementId) {

    try {
      var measure = this.datasetMetadataManagement.getById(elementId);
      datasetExportManager.cleanupSingleMeasurement(measure);
      datasetAudit.retentionRun(getAuthenticatedUserSid(), elementId);
      return ok();

    } catch (Exception e) {
      return serverError(SpLogMessage.from(e));
    }

  }

  private SpQueryResult executeQuery(DatasetMetadata dataset,
                                     ProvidedRestQueryParams params,
                                     boolean ignoreMissingValues) {
    var result = queryService.query(dataset, RestQuerySpecMapper.parse(params),
        RestQuerySpecMapper.options(params, ignoreMissingValues));
    if (params.has("forId")) {
      result.setForId(params.getAsString("forId"));
    }
    return result;
  }

  private ProvidedRestQueryParams populate(String measurementId, Map<String, String> rawParams) {
    Map<String, String> queryParamMap = new HashMap<>();
    rawParams.forEach((key, value) -> queryParamMap.put(key, String.join(",", value)));

    return new ProvidedRestQueryParams(measurementId, queryParamMap);
  }

  // Checks if the parameter for missing value behaviour is set
  private boolean isIgnoreMissingValues(String missingValueBehaviour) {
    return "ignore".equals(missingValueBehaviour);
  }
}
