/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

export class DatasetBtns {
    public static datasetTable() {
        return cy.dataCy('datalake-settings', { timeout: 10000 });
    }

    public static refreshDataLakeMeasures() {
        return cy.dataCy('refresh-data-lake-measures', { timeout: 10000 });
    }

    public static openCsvImportDialog() {
        return cy.dataCy('open-csv-import-dialog', { timeout: 10000 });
    }

    public static csvImportFileInput() {
        return cy.dataCy('csv-import-file-input', { timeout: 10000 });
    }

    public static csvImportTargetMode() {
        return cy.dataCy('csv-import-target-mode', { timeout: 10000 });
    }

    public static csvImportTargetModeNew() {
        return cy.dataCy('csv-import-target-mode-new', { timeout: 10000 });
    }

    public static csvImportTargetModeExisting() {
        return cy.dataCy('csv-import-target-mode-existing', { timeout: 10000 });
    }

    public static csvImportNewMeasurement() {
        return cy.dataCy('csv-import-new-measurement', { timeout: 10000 });
    }

    public static csvImportExistingMeasurement() {
        return cy.dataCy('csv-import-existing-measurement', { timeout: 10000 });
    }

    public static csvImportDelimiter() {
        return cy.dataCy('csv-import-delimiter', { timeout: 10000 });
    }

    public static csvImportDelimiterComma() {
        return cy.dataCy('csv-import-delimiter-comma', { timeout: 10000 });
    }

    public static csvImportNextBtn() {
        return cy.dataCy('csv-import-next-btn', { timeout: 10000 });
    }

    public static csvImportUploadBtn() {
        return cy.dataCy('csv-import-upload-btn', { timeout: 10000 });
    }

    public static csvImportCloseBtn() {
        return cy.dataCy('csv-import-close-btn', { timeout: 10000 });
    }

    public static csvImportSuccessTitle() {
        return cy.dataCy('csv-import-success-title', { timeout: 10000 });
    }

    public static csvImportColumnScope(index: number) {
        return cy
            .dataCy('csv-import-column-scope', { timeout: 10000 })
            .eq(index);
    }

    public static csvImportColumnScopeTimestamp() {
        return cy.dataCy('csv-import-column-scope-timestamp', {
            timeout: 10000,
        });
    }

    public static csvImportTimestampFormat() {
        return cy.dataCy('csv-import-timestamp-format', { timeout: 10000 });
    }

    public static csvImportSchemaMismatch() {
        return cy.dataCy('csv-import-schema-mismatch', { timeout: 10000 });
    }

    public static csvImportUnknownColumns() {
        return cy.dataCy('csv-import-unknown-columns', { timeout: 10000 });
    }

    public static csvImportUnknownColumnNames() {
        return cy.dataCy('csv-import-unknown-column-names', {
            timeout: 10000,
        });
    }

    public static csvImportIgnoreUnknownColumnsBtn() {
        return cy.dataCy('csv-import-ignore-unknown-columns', {
            timeout: 10000,
        });
    }

    public static csvImportSchemaMismatchList() {
        return cy.dataCy('csv-import-schema-mismatch-list', {
            timeout: 10000,
        });
    }

    public static csvImportSchemaMismatchItems() {
        return cy.dataCy('csv-import-schema-mismatch-item', {
            timeout: 10000,
        });
    }

    public static datasetRow(name: string) {
        return cy.contains('[data-cy="datalake-settings"] tbody tr', name, {
            timeout: 10000,
        });
    }

    public static datasetDetailsSchemaTable() {
        return cy.dataCy('dataset-details-schema-table', { timeout: 10000 });
    }

    public static datasetDetailsSchemaField(runtimeName: string) {
        return cy.dataCy(`dataset-details-schema-field-${runtimeName}`, {
            timeout: 10000,
        });
    }

    public static datasetDetailsSchemaType(runtimeName: string) {
        return cy.dataCy(`dataset-details-schema-type-${runtimeName}`, {
            timeout: 10000,
        });
    }

    public static datasetDetailsEventLimit() {
        return cy.dataCy('dataset-details-event-limit', { timeout: 10000 });
    }

    public static datasetDetailsEventsTable() {
        return cy.dataCy('dataset-details-events-table', { timeout: 30000 });
    }

    public static datasetDetailsEventCell(columnName: string) {
        return cy.dataCy(`dataset-details-event-cell-${columnName}`, {
            timeout: 30000,
        });
    }

    public static datasetDetailsCreateChart() {
        return cy.dataCy('dataset-details-create-chart', { timeout: 10000 });
    }

    public static datasetDetailsHeader() {
        return cy.dataCy('dataset-details-header', { timeout: 10000 });
    }

    public static datasetDetailsStorageName() {
        return cy.dataCy('dataset-details-storage-name', { timeout: 10000 });
    }

    public static managedResourceName() {
        return cy.dataCy('managed-resource-name', { timeout: 10000 });
    }

    public static datasetLastEventCell(name: string) {
        return this.datasetRow(name).find('[data-cy="datalake-last-event"]');
    }

    public static datalakeLastEvent() {
        return cy.dataCy('datalake-last-event', { timeout: 30000 });
    }

    public static dataLakeTruncateBtn() {
        return cy.dataCy('datalake-truncate-btn');
    }

    public static dataLakeDeleteBtn() {
        return cy.dataCy('datalake-delete-btn');
    }

    public static confirmDataLakeTruncateBtn() {
        return cy.dataCy('confirm-truncate-data-btn', { timeout: 10000 });
    }

    public static confirmDataLakeDeleteBtn() {
        return cy.dataCy('confirm-delete-data-btn', { timeout: 10000 });
    }

    public static datasetRowCheckbox(name: string) {
        return this.datasetRow(name).find('[data-cy="sp-table-row-checkbox"]');
    }

    public static multiActionSelect() {
        return cy.dataCy('sp-table-multi-action-select');
    }

    public static multiActionOptionDownload() {
        return cy.dataCy('sp-table-multi-action-option-download');
    }

    public static multiActionExecute() {
        return cy.dataCy('sp-table-multi-action-execute');
    }

    public static dataRows() {
        return cy.dataCy('dataset-data-row', { timeout: 10000 });
    }

    public static dataRow(rowIndex: number) {
        return this.dataRows().eq(rowIndex);
    }

    public static dataCell(rowIndex: number, columnName: string) {
        return this.dataRow(rowIndex).find(
            `[data-cy="dataset-details-event-cell-${columnName}"]`,
        );
    }

    public static dataCellInput() {
        return cy.dataCy('dataset-data-cell-input', { timeout: 10000 });
    }

    public static dataRowCheckbox(rowIndex: number) {
        return this.dataRow(rowIndex).find(
            '[data-cy="dataset-data-select-row"] input',
        );
    }

    public static dataRowCheckboxes() {
        return cy.dataCy('dataset-data-select-row');
    }

    public static dataEmptyState() {
        return cy.dataCy('dataset-details-events-empty', { timeout: 10000 });
    }

    public static dataEditBar() {
        return cy.dataCy('dataset-data-edit-bar');
    }

    public static dataSaveChanges() {
        return cy.dataCy('dataset-data-save', { timeout: 10000 });
    }

    public static dataDiscardChanges() {
        return cy.dataCy('dataset-data-discard', { timeout: 10000 });
    }

    public static dataDeleteRows() {
        return cy.dataCy('dataset-data-delete-rows', { timeout: 10000 });
    }

    public static dataOpenReplace() {
        return cy.dataCy('dataset-data-open-replace', { timeout: 10000 });
    }

    public static dataOpenFilters() {
        return cy.dataCy('dataset-data-open-filters', { timeout: 10000 });
    }

    public static dataFilterColumn() {
        return cy.dataCy('dataset-data-filter-column', { timeout: 10000 });
    }

    public static dataFilterColumnOption(columnName: string) {
        return cy.dataCy(`dataset-data-filter-column-option-${columnName}`, {
            timeout: 10000,
        });
    }

    public static dataFilterOperator() {
        return cy.dataCy('dataset-data-filter-operator', { timeout: 10000 });
    }

    public static dataFilterOperatorOption(operator: string) {
        return cy.get(
            `[data-cy="dataset-data-filter-operator-option-${operator}"]`,
            { timeout: 10000 },
        );
    }

    public static dataFilterValue() {
        return cy.dataCy('dataset-data-filter-value', { timeout: 10000 });
    }

    public static dataApplyFilters() {
        return cy.dataCy('dataset-data-apply-filters', { timeout: 10000 });
    }

    public static dataResetFilters() {
        return cy.dataCy('dataset-data-reset-filters', { timeout: 10000 });
    }

    public static dataActiveFilters() {
        return cy.dataCy('dataset-data-active-filter');
    }

    public static dataTimeRangeMenu() {
        return cy.get(
            '[data-cy="dataset-data-time-range"] [data-cy="time-selector-menu"]',
            { timeout: 10000 },
        );
    }

    public static dataTimeRangeQuickSelection(timeSelectionId: string) {
        return cy.dataCy(`time-selector-quick-${timeSelectionId}`, {
            timeout: 10000,
        });
    }

    public static dataStorageMismatch() {
        return cy.dataCy('dataset-data-storage-mismatch', { timeout: 10000 });
    }

    public static dataError() {
        return cy.dataCy('dataset-data-error', { timeout: 10000 });
    }

    public static replaceStorageMismatch() {
        return cy.dataCy('dataset-replace-storage-mismatch', {
            timeout: 10000,
        });
    }

    public static replaceIgnoreStorageMismatch() {
        return cy.get('[data-cy="dataset-replace-ignore-mismatch"] input', {
            timeout: 10000,
        });
    }

    public static replaceColumn() {
        return cy.dataCy('dataset-replace-column', { timeout: 10000 });
    }

    public static replaceColumnOption(columnName: string) {
        return cy.dataCy(`dataset-replace-column-option-${columnName}`, {
            timeout: 10000,
        });
    }

    public static replaceSearch() {
        return cy.dataCy('dataset-replace-search', { timeout: 10000 });
    }

    public static replaceReplacement() {
        return cy.dataCy('dataset-replace-replacement', { timeout: 10000 });
    }

    public static replaceWholeValueMode() {
        return cy.get('[data-cy="dataset-replace-mode-whole"] input', {
            timeout: 10000,
        });
    }

    public static replacePreview() {
        return cy.dataCy('dataset-replace-preview', { timeout: 10000 });
    }

    public static replaceMatches() {
        return cy.dataCy('dataset-replace-matches', { timeout: 10000 });
    }

    public static replaceConfirm() {
        return cy.dataCy('dataset-replace-confirm', { timeout: 10000 });
    }

    public static replaceDone() {
        return cy.dataCy('dataset-replace-done', { timeout: 10000 });
    }

    public static replaceClose() {
        return cy.dataCy('dataset-replace-close', { timeout: 10000 });
    }
}
