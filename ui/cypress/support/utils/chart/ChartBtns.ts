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

export class ChartBtns {
    public static refreshDataLakeMeasures() {
        return cy.dataCy('refresh-data-lake-measures');
    }

    public static dataSetSelect() {
        return cy.dataCy('data-explorer-select-data-set', { timeout: 10000 });
    }

    public static saveChartButton() {
        return cy.dataCy('save-chart-btn', { timeout: 10000 });
    }

    public static saveChartBtn() {
        return cy.dataCy('sp-manage-save');
    }

    public static manageChartButton(title) {
        return cy.dataCy('open-manage-' + title);
    }

    public static saveDashboardBtn() {
        return cy.dataCy('save-dashboard-btn');
    }

    public static discardDashboard() {
        return cy.visit('#/dashboard');
    }

    public static deleteDashboardBtn(dashboardName) {
        return cy.dataCy('delete-dashboard-' + dashboardName, {
            timeout: 10000,
        });
    }

    public static deleteChartBtn(chartName) {
        return cy.dataCy('delete-chart-' + chartName, {
            timeout: 10000,
        });
    }

    public static saveDashboardConfigurationBtn() {
        return cy.dataCy('save-dashboard-btn', { timeout: 10000 });
    }

    public static removeChartBtn(chartName) {
        return cy.dataCy('remove-' + chartName);
    }

    public static createChartBtn() {
        return cy.dataCy('create-chart-button');
    }

    public static editDashboardBtn(dashboardName) {
        return cy.dataCy('edit-dashboard-' + dashboardName);
    }

    public static viewDashboardBtn(dashboardName) {
        return cy.dataCy('view-dashboard-' + dashboardName);
    }

    public static editDashboardSettingsBtn(dashboardName) {
        return cy.dataCy('open-manage-' + dashboardName);
    }

    public static openNewChartBtn() {
        return cy.dataCy('open-new-chart', { timeout: 10000 });
    }

    public static addChartBtn(chartName: string) {
        return cy.dataCy('add-chart-btn-' + chartName.replaceAll(' ', ''), {
            timeout: 10000,
        });
    }

    public static refreshChartSelectionBtn() {
        return cy.dataCy('refresh-chart-button');
    }

    public static newDashboardDialogBtn() {
        return cy.dataCy('open-new-dashboard-dialog');
    }

    public static chartAssetCheckboxBtn() {
        return cy.dataCy('add-to-asset-chart-btn');
    }

    public static chartOptionsBtn() {
        return cy.dataCy('options-chart');
    }

    public static downloadChartDataBtn() {
        return cy.dataCy('data-view-data-download-btn');
    }

    public static manageChartBtn() {
        return cy.dataCy('manage-chart-btn');
    }

    public static confirmAssetSelectionBtn() {
        return cy
            .dataCy('asset-dialog-confirm-delete', { timeout: 10000 })
            .click();
    }

    public static chartAssetDialogCheckbox() {
        return cy
            .dataCy('sp-show-chart-asset-checkbox')
            .find('input[type="checkbox"]');
    }

    public static objectManageAssetCheckbox() {
        return cy
            .dataCy('sp-show-asset-checkbox')
            .find('input[type="checkbox"]');
    }

    public static createChartFromExistingBtn() {
        return cy.dataCy('create-chart-from-existing', { timeout: 10000 });
    }

    public static createDashboardFromExistingBtn(dashboardName: string) {
        return cy.dataCy('create-from-existing-dashboard-' + dashboardName, {
            timeout: 10000,
        });
    }

    public static alsoCopyChartsCheckbox() {
        return cy
            .dataCy('also-copy-charts', { timeout: 10000 })
            .find('input[type="checkbox"]');
    }

    public static chartNameCells() {
        return cy.dataCy('chart-name', { timeout: 10000 });
    }

    public static dashboardNameCells() {
        return cy.dataCy('dashboard-name', { timeout: 10000 });
    }

    public static managedResourceName() {
        return cy.dataCy('managed-resource-name', { timeout: 10000 });
    }

    public static editChartButton(chartName: string) {
        return cy.dataCy('edit-chart-' + chartName.replace(/ /g, ''));
    }

    public static chartSyncProblemIcon() {
        return cy.dataCy('chart-sync-problem-icon', { timeout: 60000 });
    }

    public static chartRequiresAttentionWarning() {
        return cy.dataCy('chart-requires-attention-warning');
    }

    public static editChart(chartName: string) {
        return cy.dataCy('edit-' + chartName);
    }

    public static viewChart(chartName: string) {
        return cy.dataCy('show-chart-' + chartName);
    }

    public static moreOptionsBtn(chartName) {
        return cy.dataCy('more-options-' + chartName);
    }

    public static startEditChart(chartName) {
        return cy.dataCy('start-edit-' + chartName);
    }

    public static goBackToOverviewBtn() {
        return cy.visit('#/chart');
    }

    public static discardChartBtn() {
        return cy.visit('#/chart');
    }

    public static chartDataPreview() {
        return cy.dataCy('chart-data-preview');
    }

    public static chartDataPreviewHeader() {
        return cy.dataCy('chart-data-preview-header');
    }

    public static chartDataPreviewToggle() {
        return cy.dataCy('chart-data-preview-toggle');
    }

    public static chartDataPreviewTable() {
        return cy.dataCy('chart-data-preview-table');
    }

    public static chartDataPreviewCell(columnName: string) {
        return cy.dataCy(`chart-data-preview-cell-${columnName}`);
    }

    public static chartDataPreviewEmpty() {
        return cy.dataCy('chart-data-preview-empty');
    }

    public static indicatorChart() {
        return cy.dataCy('indicator-chart');
    }

    public static indicatorChartValue() {
        return cy.dataCy('indicator-chart-value');
    }

    public static indicatorChartDelta() {
        return cy.dataCy('indicator-chart-delta');
    }

    public static indicatorChartTitle() {
        return cy.dataCy('indicator-chart-title');
    }

    public static indicatorChartDescription() {
        return cy.dataCy('indicator-chart-description');
    }

    public static indicatorChartTitleInput() {
        return cy.dataCy('data-explorer-indicator-title-input');
    }

    public static indicatorChartDescriptionInput() {
        return cy.dataCy('data-explorer-indicator-description-input');
    }

    public static indicatorChartDeltaCheckbox() {
        return cy
            .dataCy('data-explorer-select-delta-checkbox')
            .find('input[type="checkbox"]');
    }

    public static valueCardWidget() {
        return cy.dataCy('value-card-widget');
    }

    public static valueCardTitleInput() {
        return cy.dataCy('data-explorer-value-card-title-input');
    }

    public static valueCardDescriptionInput() {
        return cy.dataCy('data-explorer-value-card-description-input');
    }

    public static valueCardShowTimestampCheckbox() {
        return cy
            .dataCy('data-explorer-value-card-show-timestamp')
            .find('input[type="checkbox"]');
    }

    public static valueCardTitle() {
        return cy.dataCy('value-card-title');
    }

    public static valueCardDescription() {
        return cy.dataCy('value-card-description');
    }

    public static valueCardTimestamp() {
        return cy.dataCy('value-card-timestamp');
    }

    public static valueCardItems() {
        return cy.dataCy('value-card-item', {}, true);
    }

    public static valueCardItemLabels() {
        return cy.dataCy('value-card-item-label', {}, true);
    }

    public static valueCardItemValues() {
        return cy.dataCy('value-card-item-value', {}, true);
    }

    public static progressBarWidget() {
        return cy.dataCy('progress-bar-widget');
    }

    public static progressBarTitleInput() {
        return cy.dataCy('data-explorer-progress-title-input');
    }

    public static progressBarDescriptionInput() {
        return cy.dataCy('data-explorer-progress-description-input');
    }

    public static progressBarTargetSource() {
        return cy.dataCy('data-explorer-progress-target-source');
    }

    public static progressBarTargetValueInput() {
        return cy.dataCy('data-explorer-progress-target-value');
    }

    public static progressBarDisplayMode() {
        return cy.dataCy('data-explorer-progress-display-mode');
    }

    public static progressBarInvertCheckbox() {
        return cy
            .dataCy('data-explorer-progress-invert')
            .find('input[type="checkbox"]');
    }

    public static progressBarShowLabelCheckbox() {
        return cy
            .dataCy('data-explorer-progress-show-label')
            .find('input[type="checkbox"]');
    }

    public static progressBarTitle() {
        return cy.dataCy('progress-bar-title');
    }

    public static progressBarDescription() {
        return cy.dataCy('progress-bar-description');
    }

    public static progressBarStatus() {
        return cy.dataCy('progress-bar-status');
    }

    public static progressBarPercent() {
        return cy.dataCy('progress-bar-percent');
    }

    public static progressBarFill() {
        return cy.dataCy('progress-bar-fill');
    }

    public static progressBarPrimaryLabel() {
        return cy.dataCy('progress-bar-primary-label');
    }

    public static progressBarSecondaryLabel() {
        return cy.dataCy('progress-bar-secondary-label');
    }

    public static addNewChartBtn() {
        return cy.dataCy('add-new-chart', { timeout: 10000 });
    }

    public static dashboardAssetCheckboxBtn() {
        return cy.dataCy('sp-show-dashboard-asset-checkbox');
    }

    public static closeDashboardCreate() {
        return cy.dataCy('close-dashboard');
    }

    public static coordinateSelect(coordinate: 'latitude' | 'longitude') {
        return cy.dataCy('chart-map-select-' + coordinate).find('mat-select');
    }

    public static datasetPicker() {
        return cy.dataCy('data-explorer-select-data-set');
    }

    public static datasetInput() {
        return cy.dataCy('chart-dataset-search');
    }

    public static datasetOption(name: string) {
        // dataset names may contain spaces, which an unquoted attribute selector rejects
        return cy.dataCy(CSS.escape('chart-dataset-' + name));
    }

    public static clearDatasetSearch() {
        return cy.dataCy('chart-clear-search');
    }

    public static assetOptions() {
        return cy.dataCy('chart-asset-option');
    }

    public static browseAssets() {
        return cy.dataCy('chart-browse-assets');
    }

    public static assetSearch() {
        return cy.dataCy('chart-asset-search');
    }

    public static linkedDataset(name: string) {
        return cy.dataCy(CSS.escape('chart-asset-dataset-' + name));
    }

    public static deselectFields() {
        return cy.dataCy('chart-deselect-fields');
    }

    public static field(name: string) {
        return cy.dataCy('chart-field-' + name).find('input');
    }

    public static chooseFields() {
        return cy.dataCy('chart-choose-fields');
    }

    public static settingsSection(section: string) {
        return cy
            .dataCy('chart-section-' + section)
            .find('details')
            .first();
    }

    public static advancedFilterBtn() {
        return cy.dataCy('design-panel-data-settings-advanced-filter');
    }

    public static advancedFilterAddConditionBtn() {
        return cy.dataCy('advanced-filter-add-condition');
    }

    public static advancedFilterAddGroupBtn() {
        return cy.dataCy('advanced-filter-add-group');
    }

    public static advancedFilterGroupOperator() {
        return cy.dataCy('advanced-filter-group-operator', {}, true);
    }

    public static advancedFilterPreviewBanner() {
        return cy.dataCy('advanced-filter-preview-banner');
    }

    public static advancedFilterApplyBtn() {
        return cy.dataCy('advanced-filter-apply');
    }

    public static filterAlertBanner() {
        return cy.dataCy('filter-alert-banner', { timeout: 2000 });
    }

    public static filterFieldSelect() {
        return cy.dataCy('design-panel-data-settings-filter-field', {}, true);
    }

    public static filterOperatorSelect() {
        return cy.dataCy(
            'design-panel-data-settings-filter-operator',
            {},
            true,
        );
    }

    public static filterValueInput() {
        return cy.dataCy('design-panel-data-settings-filter-value', {}, true);
    }

    public static aggregatedQueryTypeButton() {
        return cy.dataCy('data-explorer-query-type-aggregated');
    }

    public static autoAggregateCheckbox() {
        return cy.dataCy('data-explorer-auto-aggregate-checkbox');
    }

    public static ignoreTooMuchDataWarningCheckbox() {
        return cy.dataCy('data-explorer-ignore-too-much-data-warning-checkbox');
    }

    public static dataExplorerTablePaginator() {
        return cy.dataCy('data-explorer-table-paginator');
    }

    public static resultLabelInput(fieldName: string) {
        return cy.get(
            `[data-cy="data-explorer-result-label-input-${fieldName}"]`,
        );
    }

    public static tableHeader(fieldName: string) {
        return cy.get(`[data-cy="data-explorer-table-header-${fieldName}"]`);
    }

    public static matOptionByText(text: string | RegExp) {
        return cy.get('mat-option').contains(text);
    }

    public static matOptions() {
        return cy.get('mat-option');
    }

    public static timeSeriesItemConfigToggle() {
        return cy.dataCy('time-series-item-config-toggle');
    }

    public static timeSeriesItemConfigType() {
        return cy.dataCy('time-series-item-config-type');
    }

    public static timeSeriesChart() {
        return cy.dataCy('time-series-chart');
    }

    public static columnFilterTrigger(column: string) {
        return cy.get(`[data-cy="column-filter-trigger-${column}"]`);
    }

    public static columnAdvancedFilterExpandBtn() {
        return cy.get('[data-cy="column-advanced-filter-expand-btn"]');
    }

    public static columnAdvancedFilterOptionByText(text: string) {
        return cy.get('.advanced-filter-options').contains(text);
    }

    public static columnAdvancedFilterApplyBtn() {
        return cy.dataCy('column-advanced-filter-apply-btn');
    }
}
