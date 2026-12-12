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

package org.apache.streampipes.rest.impl.dataset.importer;

import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.management.DatasetNameValidator;
import org.apache.streampipes.dataexplorer.management.InvalidDatasetNameException;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.importer.CsvImportColumn;
import org.apache.streampipes.model.dataset.importer.CsvImportConfiguration;
import org.apache.streampipes.model.dataset.importer.CsvImportRequest;
import org.apache.streampipes.model.dataset.importer.CsvImportSchemaIssueType;
import org.apache.streampipes.model.dataset.importer.CsvImportTarget;
import org.apache.streampipes.model.dataset.importer.CsvImportTargetMode;
import org.apache.streampipes.model.dataset.importer.CsvImportValidationMessage;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.vocabulary.SO;
import org.apache.streampipes.vocabulary.XSD;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CsvImportValidationServiceTest {

  @Test
  void shouldRequireUploadIdOrInlineRowsForStoredImportRequest() {
    var service = new CsvImportValidationService(mock(IDatasetMetadataManagement.class));
    var request = new CsvImportRequest();
    request.setCsvConfig(makeConfig());
    request.setTarget(makeTarget(CsvImportTargetMode.NEW, "new-measure"));
    request.setTimestampColumn("timestamp");
    request.setColumns(List.of(makeImportColumn("timestamp", "LONG", "HEADER_PROPERTY", SO.DATE_TIME)));

    var result = service.validateStoredImportRequest(request);

    assertTrue(result.stream()
                     .anyMatch(message -> "uploadId".equals(message.getField())));
  }

  @Test
  void shouldReportNameRuleViolationOfNewDatasetWithTheMessageOfTheRule() {
    var schemaManagement = mock(IDatasetMetadataManagement.class);
    when(schemaManagement.validateNewName("existing-measure"))
        .thenThrow(DatasetNameValidator.nameAlreadyExists("existing-measure"));
    when(schemaManagement.validateNewName("a/b"))
        .thenThrow(new InvalidDatasetNameException(DatasetNameValidator.SLASH_IN_NAME));
    var service = new CsvImportValidationService(schemaManagement);

    assertEquals(
        List.of("A dataset with the name 'existing-measure' already exists."),
        messages(service.validatePreviewTarget(makeTarget(CsvImportTargetMode.NEW, "existing-measure"))));
    assertEquals(
        List.of(DatasetNameValidator.SLASH_IN_NAME),
        messages(service.validateImportTarget(makeTarget(CsvImportTargetMode.NEW, "a/b"), null, null)));
    assertEquals(
        List.of(), messages(service.validatePreviewTarget(makeTarget(CsvImportTargetMode.NEW, "new-measure"))));
  }

  @Test
  void shouldResolveExistingTargetByDatasetIdAndIgnoreItsName() {
    var schemaManagement = mock(IDatasetMetadataManagement.class);
    var dataset = new DatasetMetadata();
    when(schemaManagement.resolve("dataset-id")).thenReturn(Optional.of(dataset));
    var service = new CsvImportValidationService(schemaManagement);
    var target = makeTarget(CsvImportTargetMode.EXISTING, "old name");
    target.setDatasetId("dataset-id");

    assertEquals(Optional.of(dataset), service.findExistingTarget(target));
    assertEquals(List.of(), service.validatePreviewTarget(target));
    verify(schemaManagement, never()).resolve("old name");
  }

  @Test
  void shouldResolveExistingTargetByNameIfItHasNoDatasetId() {
    var schemaManagement = mock(IDatasetMetadataManagement.class);
    var dataset = new DatasetMetadata();
    when(schemaManagement.resolve("existing-measure")).thenReturn(Optional.of(dataset));
    var service = new CsvImportValidationService(schemaManagement);

    assertEquals(
        Optional.of(dataset),
        service.findExistingTarget(makeTarget(CsvImportTargetMode.EXISTING, " existing-measure ")));
  }

  @Test
  void shouldRejectExistingTargetWithUnknownDatasetId() {
    var schemaManagement = mock(IDatasetMetadataManagement.class);
    when(schemaManagement.resolve("existing-measure")).thenReturn(Optional.of(new DatasetMetadata()));
    var service = new CsvImportValidationService(schemaManagement);
    var target = makeTarget(CsvImportTargetMode.EXISTING, "existing-measure");
    target.setDatasetId("deleted-id");

    assertEquals(List.of("The selected measurement does not exist."), messages(service.validatePreviewTarget(target)));
  }

  @Test
  void shouldReportSchemaIssuesForExistingMeasurement() {
    var schemaManagement = mock(IDatasetMetadataManagement.class);
    var existingMeasure = new DatasetMetadata();
    existingMeasure.setMeasureName("existing-measure");
    existingMeasure.setTimestampField("s0::timestamp");
    existingMeasure.setEventSchema(new EventSchema(List.of(
        makeEventProperty("temperature", XSD.FLOAT.toString(), "MEASUREMENT_PROPERTY", null)
    )));
    when(schemaManagement.resolve("existing-measure"))
        .thenReturn(Optional.of(existingMeasure));

    var service = new CsvImportValidationService(schemaManagement);
    var importSchema = new EventSchema(List.of(
        makeEventProperty("event_time", XSD.LONG.toString(), "HEADER_PROPERTY", SO.DATE_TIME),
        makeEventProperty("temperature", XSD.STRING.toString(), "DIMENSION_PROPERTY", null)
    ));

    var issues = service.validateSchemaTarget(
        makeTarget(CsvImportTargetMode.EXISTING, "existing-measure"),
        importSchema,
        "event_time"
    );

    assertEquals(3, issues.size());
    assertTrue(issues.stream()
                     .anyMatch(issue -> issue.getType() == CsvImportSchemaIssueType.TIMESTAMP_COLUMN_MISMATCH));
    assertTrue(issues.stream()
                     .anyMatch(issue -> issue.getType() == CsvImportSchemaIssueType.COLUMN_TYPE_MISMATCH));
    assertTrue(issues.stream()
                     .anyMatch(issue -> issue.getType() == CsvImportSchemaIssueType.COLUMN_SCOPE_MISMATCH));
  }

  @Test
  void shouldThrowWhenExistingMeasurementIsMissing() {
    var schemaManagement = mock(IDatasetMetadataManagement.class);

    var service = new CsvImportValidationService(schemaManagement);

    var exception = assertThrows(
        CsvImportValidationException.class,
        () -> service.requireExistingTarget(makeTarget(CsvImportTargetMode.EXISTING, "missing-measure"))
    );

    assertFalse(exception.getValidationMessages()
                         .isEmpty());
    assertTrue(exception.getValidationMessages()
                        .get(0)
                        .getMessage()
                        .contains("does not exist"));
  }

  private List<String> messages(List<CsvImportValidationMessage> validationMessages) {
    return validationMessages.stream().map(CsvImportValidationMessage::getMessage).toList();
  }

  private CsvImportConfiguration makeConfig() {
    var config = new CsvImportConfiguration();
    config.setDelimiter(",");
    config.setDecimalSeparator(".");
    config.setHasHeader(true);
    return config;
  }

  private CsvImportTarget makeTarget(CsvImportTargetMode mode, String measurementName) {
    var target = new CsvImportTarget();
    target.setMode(mode);
    target.setMeasurementName(measurementName);
    return target;
  }

  private CsvImportColumn makeImportColumn(
      String runtimeName,
      String runtimeType,
      String propertyScope,
      String semanticType
  ) {
    var column = new CsvImportColumn();
    column.setCsvColumn(runtimeName);
    column.setRuntimeName(runtimeName);
    column.setRuntimeType(runtimeType);
    column.setPropertyScope(propertyScope);
    column.setSemanticType(semanticType);
    return column;
  }

  private EventProperty makeEventProperty(
      String runtimeName,
      String runtimeType,
      String propertyScope,
      String semanticType
  ) {
    var property = new EventPropertyPrimitive();
    property.setRuntimeName(runtimeName);
    property.setRuntimeType(runtimeType);
    property.setPropertyScope(propertyScope);
    property.setSemanticType(semanticType);
    return property;
  }
}
