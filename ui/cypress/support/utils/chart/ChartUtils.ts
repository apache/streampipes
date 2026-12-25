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

import { DatasetFilterConfig } from '../../model/DatasetFilterConfig';
import { ChartWidget } from '../../model/ChartWidget';
import { DataSetUtils } from '../DataSetUtils';
import { PrepareTestDataUtils } from '../PrepareTestDataUtils';
import { GeneralUtils } from '../GeneralUtils';
import { ChartBtns } from './ChartBtns';
import { SharedBtns } from '../shared/SharedBtns';
import { DatasetSeedUtils } from '../dataset/DatasetSeedUtils';
import { ConnectBtns } from '../connect/ConnectBtns';

export class ChartUtils {
    public static ADAPTER_NAME = 'datalake_configuration';

    public static goToDataset(discardUnsavedChanges: boolean = true) {
        cy.visit('#/chart');
        if (!discardUnsavedChanges) {
            return;
        }

        cy.get('sp-chart-overview, [data-cy="cancel-delete"]:visible', {
            timeout: 10000,
        }).then($elements => {
            if ($elements.filter('[data-cy="cancel-delete"]').length > 0) {
                SharedBtns.confirmDialogCancelBtn().click();
            }
        });
        cy.location('hash', { timeout: 10000 }).should('eq', '#/chart');
        cy.get('sp-chart-overview', { timeout: 10000 }).should('be.visible');
    }

    public static goToDashboard() {
        cy.wait(1000);
        cy.visit('#/dashboard');
    }

    public static checkAmountOfCharts(amount: number) {
        ChartUtils.goToDataset();
        this.checkAmount(amount);
    }

    public static checkAmountOfDashboards(amount: number) {
        ChartUtils.goToDashboard();
        this.checkAmount(amount);
    }

    public static checkAmount(amount: number) {
        if (amount === 0) {
            // The wait is needed because the default value is the no-table-entries element.
            // It must be waited till the data is loaded. Once a better solution is found, this can be removed.
            cy.wait(1000);
            cy.dataCy('no-table-entries').should('be.visible');
        } else {
            ConnectBtns.moreOptions().should('have.length', amount);
        }
    }

    public static checkChartCanBeEdited(chartName: string) {
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editChartButton(chartName).should('exist');
        });
    }

    public static checkChartCanNotBeEdited(chartName: string) {
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editChartButton(chartName).should('not.exist');
        });
    }

    public static checkDashboardCanBeEdited(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editDashboardBtn(dashboardName).should('exist');
        });
    }

    public static checkDashboardCanNotBeEdited(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editDashboardBtn(dashboardName).should('not.exist');
        });
    }

    public static initDataLakeTests() {
        cy.initStreamPipesTest();
        ChartUtils.loadRandomDataSetIntoDataLake();
    }

    public static loadDataIntoDataLake(
        dataSet: string,
        format: 'csv' | 'json_array' = 'csv',
    ) {
        if (format === 'csv') {
            return DatasetSeedUtils.importCsvFixture({
                fixture: dataSet,
                measurementName: ChartUtils.ADAPTER_NAME,
                delimiter: ';',
                timestampColumn: 'timestamp',
                columnOverrides: {
                    randomtext: {
                        propertyScope: 'DIMENSION_PROPERTY',
                    },
                },
            });
        } else {
            return DatasetSeedUtils.importJsonArrayFixture({
                fixture: dataSet,
                measurementName: ChartUtils.ADAPTER_NAME,
                timestampColumn: 'timestamp',
            });
        }
    }

    public static createChart(
        dataSet: string,
        widgetType: string,
        ignoreTimeSelection = false,
    ) {
        ChartUtils.goToDataset();
        ChartUtils.createAndEditChart();

        if (!ignoreTimeSelection) {
            ChartUtils.selectTimeRange(
                new Date(2020, 10, 20, 22, 44),
                ChartUtils.getFutureDate(),
            );
        }

        ChartUtils.selectDataSet(dataSet);
        ChartUtils.dataConfigSelectAllFields();

        ChartUtils.openVisualizationConfig();
        ChartUtils.selectVisualizationType(widgetType);

        cy.wait(1000);
    }

    public static addAssetsToDashboard(assetNameList: string[]) {
        cy.dataCy('sp-show-asset-checkbox')
            .find('input[type="checkbox"]')
            .then($checkbox => {
                if (!$checkbox.prop('checked')) {
                    cy.wrap($checkbox).click();
                }
            });

        cy.get('mat-tree.asset-tree', { timeout: 10000 }).should('exist');
        assetNameList.forEach(assetName => {
            const assetHierarchy = assetName.split('.');
            const lastElement = assetHierarchy[assetHierarchy.length - 1];
            const firstElements = assetHierarchy.slice(0, -1);

            firstElements.forEach(el => {
                cy.dataCy(`toggle-${el}`).click();
            });

            cy.get('mat-tree.asset-tree')
                .find('.mat-tree-node')
                .contains(lastElement)
                .click();
        });
    }

    public static createNewDashboard(name: string) {
        ChartUtils.goToDashboard();
        ChartUtils.addNewDashboard(name);
        ChartUtils.waitForDashboardInOverview(name);
    }

    public static createNewDashboardWithAssetLinks(
        name: string,
        assetNameList: string[],
    ) {
        ChartUtils.goToDashboard();
        ChartUtils.addNewDashboard(name);
        ChartUtils.addAssetsToDashboard(assetNameList);
        ChartUtils.saveChart();
        ChartUtils.waitForDashboardInOverview(name);
    }

    public static addNewDashboard(name: string) {
        ChartBtns.newDashboardDialogBtn().click();
        ChartBtns.saveDashboardBtn().click();
        cy.dataCy('managed-resource-name').type(name);
        ChartBtns.saveChartBtn().click();
    }

    public static addNewDashboardwithAssets(name: string, assetNameList) {
        ChartBtns.newDashboardDialogBtn().click();
        ChartBtns.saveDashboardBtn().click();
        cy.dataCy('managed-resource-name').type(name);
        ChartUtils.addAssetsToDashboard(assetNameList);
        ChartBtns.saveChartBtn().click();
    }

    public static createDashboardWithLinkedAssets(chart, name, assetNameList) {
        ChartUtils.goToDataset();

        ChartUtils.createTableChart(ChartUtils.ADAPTER_NAME);

        ChartUtils.saveChartConfiguration(false, false, chart);

        ChartUtils.goToDashboard();

        //ADD Assets
        ChartUtils.addNewDashboardwithAssets(name, assetNameList);
        ChartUtils.waitForDashboardInOverview(name);
    }

    public static saveChart() {
        return ChartBtns.saveChartBtn().click();
    }

    public static saveDashboard() {
        ChartBtns.saveDashboardBtn().click();
        // Saving returns to the overview. Leaving the dashboard before that, e.g. by logging out, opens
        // the unsaved changes dialog, which blocks the navigation.
        cy.dataCy('save-dashboard-btn', { timeout: 10000 }).should('not.exist');
    }

    public static waitForDashboardInOverview(name: string) {
        cy.dataCy('sp-manage-save', { timeout: 10000 }).should('not.exist');
        ChartUtils.goToDashboard();
        cy.contains('[role="row"], tr, mat-row', name, {
            timeout: 10000,
        }).should('be.visible');
    }

    public static createTableChart(
        dataSet: string,
        ignoreTimeSelection = false,
    ) {
        this.createChart(dataSet, ChartWidget.TABLE, ignoreTimeSelection);
    }

    public static createTimeSeriesChart(dataSet: string) {
        this.createChart(dataSet, ChartWidget.TIME_SERIES);
    }
    public static renameChart(newName: string) {
        cy.dataCy('managed-resource-name').clear().type(newName);
        cy.dataCy('managed-resource-name').should('have.value', newName);
    }

    public static renameDashboard(newName: string) {
        cy.dataCy('managed-resource-name').clear().type(newName);
        cy.dataCy('managed-resource-name').should('have.value', newName);
    }

    public static loadRandomDataSetIntoDataLake() {
        PrepareTestDataUtils.loadDataIntoDataLake('fileTest/random.csv');
    }

    public static createAndEditDashboard(name: string) {
        // Create new dashboard
        ChartBtns.newDashboardDialogBtn().click();
        ChartBtns.saveDashboardBtn().click();
        // Configure dashboard
        cy.dataCy('managed-resource-name').type(name);
        ChartBtns.saveChartBtn().click();
        cy.contains('[role="row"], tr, mat-row', name, {
            timeout: 10000,
        }).should('be.visible');

        this.editDashboard(name);
    }

    public static addChartToDashboard(
        chartName: string,
        ignoreTimeRange = false,
    ) {
        if (!ignoreTimeRange) {
            this.selectTimeRange(
                new Date(2020, 10, 20, 22, 44),
                this.getFutureDate(),
            );
        }

        ChartBtns.refreshChartSelectionBtn().should('not.be.disabled');
        ChartBtns.addChartBtn(chartName)
            .should('be.visible')
            .click('bottom', { scrollBehavior: false });
    }

    public static createAndEditChart() {
        ChartBtns.openNewChartBtn().click();
        cy.location('hash').should('include', '/chart/create');
        cy.location('hash').should('include', 'editMode=true');
    }

    public static removeChart(chartName: string) {
        ChartBtns.removeChartBtn(chartName).click();
    }

    public static editDashboard(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editDashboardBtn(dashboardName).click();
        });
    }

    public static viewDashboard(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.viewDashboardBtn(dashboardName).click();
        });
    }

    public static editDashboardSettings(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editDashboardSettingsBtn(dashboardName).click();
        });
    }

    public static editChart(chartName: string) {
        // Click edit button
        // following only works if single view is available
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.editChartButton(chartName).click();
        });
    }

    /**
     * Opens the 'Create from existing' flow for a chart shown in the overview.
     */
    public static createChartFromExisting(chartName: string) {
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.createChartFromExistingBtn().click();
        });
        cy.location('hash', { timeout: 10000 }).should(
            'include',
            '/chart/create',
        );
        cy.location('hash').should('include', 'from=');
    }

    /**
     * Saves a chart opened via 'Create from existing'.
     * Asserts that the title is prefilled as a copy of the source name and
     * optionally renames the copy before storing it.
     */
    public static saveChartFromExisting(sourceName: string, newName?: string) {
        ChartBtns.saveChartButton().click({ force: true });
        ChartUtils.assertCopyNameAndRename(sourceName, newName);
        ChartBtns.saveChartBtn().should('be.visible').click();
        ChartBtns.openNewChartBtn().should('be.visible');
    }

    /**
     * Saves a dashboard opened via 'Create from existing'.
     * Asserts that the title is prefilled as a copy of the source name and
     * optionally creates copies of all charts of the dashboard.
     */
    public static saveDashboardFromExisting(
        sourceName: string,
        copyCharts = false,
        newName?: string,
    ) {
        ChartBtns.saveDashboardConfigurationBtn().click();
        ChartUtils.assertCopyNameAndRename(sourceName, newName);
        if (copyCharts) {
            ChartBtns.alsoCopyChartsCheckbox().check({ force: true });
        }
        ChartBtns.saveChartBtn().should('be.visible').click();
        ChartBtns.newDashboardDialogBtn().should('be.visible');
    }

    private static assertCopyNameAndRename(
        sourceName: string,
        newName?: string,
    ) {
        ChartBtns.managedResourceName()
            .invoke('val')
            .should('match', GeneralUtils.copyNamePattern(sourceName));
        if (newName) {
            ChartBtns.managedResourceName().clear().type(newName);
        }
    }

    public static checkChartListed(chartName: string) {
        GeneralUtils.checkNameCellsContain(
            ChartBtns.chartNameCells(),
            chartName,
        );
    }

    public static checkDashboardListed(dashboardName: string) {
        GeneralUtils.checkNameCellsContain(
            ChartBtns.dashboardNameCells(),
            dashboardName,
        );
    }

    /**
     * Leaves the chart editor of a copy without saving it.
     */
    public static discardChartFromExisting() {
        ChartBtns.goBackToOverviewBtn();
        SharedBtns.confirmDialogCancelBtn().should('be.visible').click();
        ChartBtns.openNewChartBtn().should('be.visible');
    }

    /**
     * Opens the 'Create from existing' flow for a dashboard shown in the overview.
     */
    public static createDashboardFromExisting(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.createDashboardFromExistingBtn(dashboardName).click();
        });
        cy.location('hash', { timeout: 10000 }).should(
            'include',
            'sourceDashboardId=',
        );
    }

    public static manageChart(chartName: string) {
        // Click edit button
        // following only works if single view is available
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.manageChartButton(chartName).click();
        });
    }

    public static saveChartConfiguration(
        confirmSave: boolean = false,
        withoutConfig: boolean = true,
        name: string = 'New Chart',
    ) {
        if (withoutConfig) {
            ChartBtns.saveChartButton().click({
                force: true,
            });
        } else {
            ChartBtns.saveChartButton().click({
                force: true,
            });
            cy.dataCy('managed-resource-name').clear().type(name);
            ChartBtns.saveChartBtn().should('be.visible');
            ChartBtns.saveChartBtn().click();
        }
        if (confirmSave) {
            SharedBtns.confirmDialogConfirmBtn().click();
        }
        ChartBtns.openNewChartBtn().should('be.visible');
    }

    public static saveDashboardConfiguration() {
        ChartBtns.saveDashboardConfigurationBtn().click();
    }

    public static getEmptyDashboardInformation() {
        return cy.dataCy('empty-dashboard');
    }

    public static addChartsToAsset(assetNameList = []) {
        ChartBtns.chartOptionsBtn().click();
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.manageChartBtn().click();
        });
        ChartUtils.addDashboardToAsset(assetNameList);
        ChartBtns.saveChartBtn().click();
    }

    public static addChartDialogAssets(assetNameList = []) {
        ChartBtns.chartAssetDialogCheckbox().then($checkbox => {
            if (!$checkbox.prop('checked')) {
                cy.wrap($checkbox).check({ force: true });
            }
        });
        this.addToAsset(assetNameList);
        ChartBtns.confirmAssetSelectionBtn();
    }

    public static addDashboardToAsset(assetNameList = []) {
        ChartBtns.objectManageAssetCheckbox().then($checkbox => {
            if (!$checkbox.prop('checked')) {
                cy.wrap($checkbox).check({ force: true });
            }
        });
        this.addToAsset(assetNameList);
    }

    public static addToAsset(assetNameList = []) {
        cy.get('mat-tree.asset-tree', { timeout: 10000 }).should('exist');

        assetNameList.forEach(assetName => {
            cy.get('mat-tree.asset-tree')
                .find('.mat-tree-node')
                .contains(assetName)
                .click();
        });
    }

    public static deleteDashboard(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.deleteDashboardBtn(dashboardName).click();
        });
        SharedBtns.confirmDialogConfirmBtn().click();
    }

    public static deleteChart(chartName: string) {
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.deleteChartBtn(chartName).click();
        });
        SharedBtns.confirmDialogConfirmBtn().click();
    }

    public static cancelDeleteDashboard(dashboardName: string) {
        GeneralUtils.openMenuForRow(dashboardName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.deleteDashboardBtn(dashboardName).click();
        });
        SharedBtns.confirmDialogCancelBtn().click();
    }

    public static cancelDeleteChart(chartName: string) {
        GeneralUtils.openMenuForRow(chartName);
        GeneralUtils.visibleMaterialMenu().within(() => {
            ChartBtns.deleteChartBtn(chartName).click();
        });
        SharedBtns.confirmDialogCancelBtn().click();
    }

    public static editSavedChart(chartName: string) {
        ChartBtns.editChart(chartName).click();
    }

    public static startEditChart(chartName: string) {
        ChartBtns.moreOptionsBtn(chartName).click();
        ChartBtns.startEditChart(chartName).click();
    }

    public static saveAndReEditChart(chartName: string) {
        // Save chart configuration
        ChartBtns.saveChartButton().click();
        ChartBtns.openNewChartBtn().should('be.visible');
        ChartUtils.editChart(chartName);
    }

    public static saveAndEditChart(chartName: string) {
        // Save chart configuration
        ChartBtns.saveChartButton().click();
        cy.dataCy('managed-resource-name').clear().type(chartName);
        ChartBtns.saveChartBtn().click();
        ChartBtns.openNewChartBtn().should('be.visible');
        ChartUtils.editChart(chartName);
    }

    public static saveAndReEditDashboard(dashboardName: string) {
        // Save dashboard configuration
        ChartUtils.saveDashboardConfiguration();
        ChartUtils.editDashboard(dashboardName);
    }

    public static clickTab(tabName: string) {
        // Click start tab to go to overview
        cy.get('div').contains(tabName).parent().click();
    }

    public static goBackToOverview() {
        ChartUtils.goToDataset();
    }

    public static addNewChart() {
        ChartBtns.addNewChartBtn().click();
    }

    public static selectCoordinateField(
        coordinate: 'latitude' | 'longitude',
        field: string,
    ) {
        ChartBtns.coordinateSelect(coordinate).click();
        cy.contains('[role=listbox] mat-option', field).click();
    }

    public static selectDataSet(dataSet: string) {
        this.assertSelectDataSet(dataSet);
        ChartBtns.datasetOption(dataSet).click();
        ChartBtns.datasetPicker().should('have.value', dataSet);
    }

    public static expectSelectedDataSet(dataSet: string) {
        ChartBtns.dataSetSelect().should('have.value', dataSet);
    }

    public static assertSelectDataSet(dataSet: string) {
        ChartBtns.datasetPicker().click();
        ChartBtns.datasetInput().should('be.visible').type(dataSet);
        ChartBtns.datasetOption(dataSet).should('be.visible');
    }

    public static browseAsset(name: string) {
        ChartBtns.datasetPicker().click();
        ChartBtns.browseAssets().click();
        ChartBtns.assetSearch().type(name);
        ChartBtns.assetOptions()
            .contains(
                new RegExp('^\\s*' + Cypress._.escapeRegExp(name) + '\\s*$'),
            )
            .click();
    }

    /**
     * Checks if filters are set in the chart configuration.
     * @param amountOfFilter the amount of filters that should be set. 0 if no filter should be visible
     */
    public static checkIfFilterIsSet(amountOfFilter: number) {
        this.openSettingsSection('filters');
        cy.wait(1000);
        if (amountOfFilter === 0) {
            cy.dataCy('design-panel-data-settings-filter-field').should(
                'not.exist',
            );
        } else {
            cy.dataCy('design-panel-data-settings-filter-field', {
                timeout: 20000,
            }).should('be.visible');
        }
    }

    /**
     * This method validates that the defined filter options are available in the UI
     * @param expectedFilterOptions
     */
    public static validateFilterOptions(
        expectedFilterOptions: ('=' | '<' | '<=' | '>=' | '>' | '!=')[],
    ) {
        // Selecting an operator updates the table before its closing animation
        // necessarily finishes. Wait for the old panel before reopening it.
        cy.dataCy('operator-', {}, true).should('not.exist');
        cy.dataCy('design-panel-data-settings-filter-operator').click();
        cy.dataCy('design-panel-data-settings-filter-operator').should(
            'have.attr',
            'aria-expanded',
            'true',
        );
        cy.dataCy('operator-', {}, true).should(
            'have.length',
            expectedFilterOptions.length,
        );

        expectedFilterOptions.forEach(option => {
            const escapedOption = option.replace(/([=<>!])/g, '\\$1');
            cy.dataCy('operator-' + escapedOption).should('be.visible');
        });

        // Reselect the current option to close the panel without changing the filter.
        cy.dataCy('operator-', {}, true)
            .filter('[aria-selected="true"]')
            .should('have.length', 1)
            .click();
        cy.dataCy('design-panel-data-settings-filter-operator').should(
            'have.attr',
            'aria-expanded',
            'false',
        );
        cy.dataCy('operator-', {}, true).should('not.exist');
    }

    public static validateAutoCompleteOptions(options: string[]) {
        cy.dataCy('design-panel-data-settings-filter-value')
            .click({ force: true })
            .dataCy('autocomplete-value-', {}, true)
            .should('have.length', options.length);

        options.forEach(option => {
            cy.dataCy('autocomplete-value-' + option).should('be.visible');
        });
    }

    /**
     * In the data set panel select all property fields
     */
    public static dataConfigSelectAllFields() {
        this.openSettingsSection('fields');
        cy.dataCy('data-explorer-data-set-field-select-all').click();
    }

    public static dataConfigAddFilter(filterConfig: DatasetFilterConfig) {
        this.openSettingsSection('filters');
        cy.dataCy('design-panel-data-settings-add-filter').click();

        // Select field
        cy.dataCy('design-panel-data-settings-filter-field')
            .click()
            .get('mat-option')
            .contains(filterConfig.field)
            .click();

        // Select value
        cy.dataCy('design-panel-data-settings-filter-value').type(
            filterConfig.value,
        );

        // Select operator
        cy.dataCy('design-panel-data-settings-filter-operator')
            .click()
            .get('mat-option')
            .contains(filterConfig.operator)
            .click();
    }

    public static selectTimeSeriesDisplayType(displayType: string) {
        ChartBtns.timeSeriesItemConfigType().click();
        ChartBtns.matOptionByText(displayType).click();
        // The panel ignores clicks while it closes, so wait until it is gone
        // before the next select is opened.
        ChartBtns.matOptions().should('not.exist');
    }

    public static dataConfigRemoveFilter() {
        this.openSettingsSection('filters');
        cy.dataCy('design-panel-data-settings-remove-filter')
            .first()
            .click({ force: true });
    }

    public static clickGroupBy(propertyName: string) {
        this.openSettingsSection('group');
        cy.dataCy('data-explorer-group-by-' + propertyName)
            .children()
            .click();
    }

    public static clickOrderBy(order: string) {
        this.openSettingsSection('sort');
        if (order == 'ascending') {
            cy.dataCy('ascending-radio-button').click();
        } else {
            cy.dataCy('descending-radio-button').click();
        }
    }

    public static selectAggregatedQueryType() {
        this.openSettingsSection('query');
        ChartBtns.aggregatedQueryTypeButton().click();
    }

    public static enableAutoAggregate() {
        ChartBtns.autoAggregateCheckbox()
            .find('input[type="checkbox"]')
            .first()
            .then($checkbox => {
                if (!$checkbox.prop('checked')) {
                    cy.wrap($checkbox).check({ force: true });
                }
            });
    }

    /**
     * Select visualization type
     */
    public static selectVisualizationType(type: string | 'table') {
        // Select visualization type
        cy.dataCy('data-explorer-select-visualization-type', { timeout: 10000 })
            .click()
            .dataCy(`select-widget-${type}`)
            .click();
    }

    public static selectDataConfig() {
        this.selectChartConfigTab(0);
    }

    public static openVisualizationConfig() {
        this.selectChartConfigTab(1);
    }

    public static openSettingsSection(section: string) {
        ChartBtns.settingsSection(section).then($details => {
            if (!$details.prop('open')) {
                cy.wrap($details).children('summary').click();
            }
        });
    }

    // Workaround: mat-tab does not render the data-cy attribute, so we select tabs by index.
    // Using the label is not reliable due to multi-language support.
    private static selectChartConfigTab(tabNumber: number) {
        cy.get('sp-chart-designer-panel [role=tab]').eq(tabNumber).click();
    }

    public static selectChartNameAndSave(chartName: string) {
        ChartBtns.saveChartButton().click();
        cy.dataCy('managed-resource-name').clear().type(chartName);
        ChartBtns.saveChartBtn().click();
    }

    public static checkResults(
        datasetName: string,
        fileRoute: string,
        ignoreTime: boolean,
    ) {
        const fileType = this.getFileType(fileRoute);

        this.fetchDataLakeResults(datasetName, fileType).then(
            actualResultString =>
                this.compareResults(
                    actualResultString,
                    fileRoute,
                    fileType,
                    ignoreTime,
                ),
        );
    }

    public static clearDatasetData(datasetName: string) {
        const token = window.localStorage.getItem('auth-token');
        return cy
            .request({
                method: 'DELETE',
                url: `/streampipes-backend/api/v4/datalake/measurements/${datasetName}`,
                failOnStatusCode: false,
                headers: {
                    Authorization: `Bearer ${token}`,
                },
            })
            .then(response => {
                expect(response.status).to.be.oneOf([200, 403, 404]);
            });
    }

    private static getFileType(fileRoute: string): 'csv' | 'json' {
        return fileRoute.endsWith('.csv') ? 'csv' : 'json';
    }

    private static fetchDataLakeResults(
        datasetName: string,
        fileType: 'csv' | 'json',
    ): Cypress.Chainable<string> {
        return cy
            .request({
                method: 'GET',
                url: `/streampipes-backend/api/v4/datalake/measurements/${datasetName}/download?format=${fileType}&delimiter=semicolon`,
                headers: {
                    'content-type': 'application/octet-stream',
                },
                auth: {
                    bearer: window.localStorage.getItem('auth-token'),
                },
            })
            .then(response => response.body);
    }

    private static compareResults(
        actualResultString: string,
        fileRoute: string,
        fileType: 'csv' | 'json',
        ignoreTime?: boolean,
    ) {
        cy.readFile(fileRoute).then(expectedResult => {
            if (fileType === 'csv') {
                DataSetUtils.csvEqual(
                    actualResultString,
                    expectedResult,
                    ignoreTime,
                );
            } else if (fileType === 'json') {
                DataSetUtils.jsonFilesEqual(
                    actualResultString,
                    expectedResult,
                    ignoreTime,
                );
            }
        });
    }

    public static selectTimeRange(from: Date, to: Date) {
        cy.location('hash').then(hash => {
            const [route, queryString] = hash.split('?');
            const searchParams = new URLSearchParams(queryString ?? '');

            searchParams.set('startDate', from.getTime().toString());
            searchParams.set('endDate', to.getTime().toString());

            const updatedHash = `${route}?${searchParams.toString()}`;
            cy.window().then(win => {
                win.location.hash = updatedHash;
            });
        });

        cy.location('hash').should('contain', `startDate=${from.getTime()}`);
        cy.location('hash').should('contain', `endDate=${to.getTime()}`);
    }

    public static navigateCalendar(direction: string, numberOfMonths: number) {
        for (let i = 0; i < numberOfMonths; i++) {
            cy.get(`button.mat-calendar-${direction}-button`).click();
        }
    }

    public static selectDay(day: number) {
        cy.get(
            `button:has(span.mat-calendar-body-cell-content:contains("${day}"))`,
        )
            .first()
            .click();
    }

    public static openTimeSelectorMenu() {
        cy.dataCy('time-selector-menu', { timeout: 10000 }).click();
    }

    public static applyCustomTimeSelection() {
        cy.dataCy('apply-custom-time').click();
    }

    public static setTimeInput(field: string, date: Date) {
        cy.dataCy(field).type(ChartUtils.makeTimeString(date));
    }

    public static makeTimeString(date: Date) {
        return date.toTimeString().slice(0, 5);
    }

    public static getFutureDate() {
        const currentDate = new Date();
        currentDate.setMonth(currentDate.getMonth() + 1);

        return currentDate;
    }

    public static checkRowsDashboardTable(amount: number) {
        cy.dataCy('dashboard-table-overview', {
            timeout: 10000,
        }).should('have.length', amount);
    }

    public static checkRowsChartsTable(amount: number) {
        cy.dataCy('charts-table-overview', {
            timeout: 10000,
        }).should('have.length', amount);
    }

    public static checkIfConfirmationDialogIsShowing(): void {
        cy.dataCy('confirm-dialog').should('be.visible');
    }
    public static createChartWithAssets(assetNames) {
        ChartUtils.loadDataIntoDataLake('datalake/sample.csv');

        // Create Diagram
        ChartUtils.createTableChart(ChartUtils.ADAPTER_NAME);
        //Save
        ChartBtns.saveChartButton().click();
        ChartUtils.addChartName('NewWidget');
        ChartUtils.addDashboardToAsset(assetNames);
        ChartBtns.saveChartBtn().click();
        ChartBtns.openNewChartBtn().should('be.visible');
    }

    public static addChartName(name) {
        cy.dataCy('managed-resource-name').clear().type(name);
    }
}
