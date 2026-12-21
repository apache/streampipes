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

import { StaticPropertyUtils } from '../userInput/StaticPropertyUtils';
import { AdapterInput } from '../../model/AdapterInput';
import { ConnectEventSchemaUtils } from './ConnectEventSchemaUtils';
import { ChartUtils } from '../chart/ChartUtils';
import { ConnectBtns } from './ConnectBtns';
import { AdapterBuilder } from '../../builder/AdapterBuilder';
import { UserUtils } from '../UserUtils';
import { PipelineUtils } from '../pipeline/PipelineUtils';
import { GeneralUtils } from '../GeneralUtils';
import { SharedUtils } from '../shared/SharedUtils';
import { SharedBtns } from '../shared/SharedBtns';

export class ConnectUtils {
    private static readonly TRANSFORMATION_SCRIPT_PREFIX =
        'function transform(event, out, ctx) {\n';
    private static readonly TRANSFORMATION_SCRIPT_SUFFIX = '\n}';

    public static goToConnect() {
        cy.visit('#/connect');
        cy.dataCy('connect-create-new-adapter-button').should('be.visible');
    }

    public static testAdapter(
        adapterConfiguration: AdapterInput,
        adapterStartFails = false,
    ) {
        ConnectUtils.goToConnect();

        ConnectUtils.goToNewAdapterPage();

        ConnectUtils.selectAdapter(adapterConfiguration.adapterType);

        ConnectUtils.configureAdapter(adapterConfiguration);

        ConnectUtils.configureSchema(adapterConfiguration);

        ConnectUtils.eventSchemaWithFieldsShouldBeVisible();

        if (adapterConfiguration.timestampProperty) {
            ConnectEventSchemaUtils.markPropertyAsTimestamp(
                adapterConfiguration.timestampProperty,
            );
        }

        ConnectEventSchemaUtils.changePropertyDataTypes(
            adapterConfiguration.dataTypeChanges,
        );

        ConnectUtils.configureDimensionProperties(adapterConfiguration);

        ConnectEventSchemaUtils.configureFieldsNextBtnEnabled();
        ConnectBtns.configureFieldsNextBtn().click();

        ConnectUtils.startAdapter(
            adapterConfiguration,
            false,
            adapterStartFails,
        );
    }

    public static addAdapter(adapterConfiguration: AdapterInput) {
        ConnectUtils.goToConnect();

        ConnectUtils.goToNewAdapterPage();

        ConnectUtils.selectAdapter(adapterConfiguration.adapterType);

        ConnectUtils.configureAdapter(adapterConfiguration);

        cy.wait(1000);

        ConnectUtils.finishEventSchemaConfiguration();

        ConnectUtils.eventSchemaWithFieldsShouldBeVisible();

        ConnectUtils.configureDimensionProperties(adapterConfiguration);

        if (adapterConfiguration.timestampProperty) {
            ConnectEventSchemaUtils.markPropertyAsTimestamp(
                adapterConfiguration.timestampProperty,
            );
        }

        ConnectUtils.finishConfigureFieldsConfiguration();
    }

    /**
     * Opens the 'Create from existing' flow for an adapter shown in the overview.
     */
    public static createAdapterFromExisting(adapterName: string) {
        ConnectUtils.goToConnect();
        ConnectBtns.openActionsMenu(adapterName);
        ConnectBtns.createAdapterFromExisting().should('be.visible').click();
        cy.location('hash', { timeout: 10000 }).should(
            'include',
            '/connect/create-from-existing/',
        );
    }

    public static checkAdapterListed(adapterName: string) {
        GeneralUtils.checkNameCellsContain(
            ConnectBtns.adapterNameCells(),
            adapterName,
        );
    }

    /**
     * Walks through the prefilled wizard of a copied adapter and stores it.
     * Asserts that the name is prefilled as a copy of the source name and
     * optionally renames the copy before storing it.
     */
    public static storeAdapterFromExisting(
        sourceName: string,
        newName?: string,
    ) {
        ConnectUtils.finishAdapterSettings();
        ConnectUtils.finishEventSchemaConfiguration();
        ConnectUtils.finishConfigureFieldsConfiguration();

        ConnectBtns.adapterNameInput()
            .invoke('val')
            .should('match', GeneralUtils.copyNamePattern(sourceName));
        if (newName) {
            ConnectBtns.adapterNameInput().clear().type(newName);
        }

        ConnectBtns.storeNewAdapter().click();
        ConnectBtns.connectAdapterAddedSuccessfully().should('be.visible');
        ConnectUtils.closeAdapterPreview();
    }

    public static addAdapterWithLinkedAssets(
        adapterConfiguration: AdapterInput,
        assetNameList,
    ) {
        ConnectUtils.addAdapter(adapterConfiguration);

        ConnectUtils.startAdapter(
            adapterConfiguration,
            false,
            false,
            true,
            assetNameList,
        );
    }

    public static configureSchema(adapterConfiguration: AdapterInput) {
        ConnectBtns.configureSchemaEventPreviewOriginal().should('be.visible');
        ConnectBtns.scriptActiveToggle().click();

        ConnectBtns.configureSchemaEventPreviewOriginal().should('be.visible');
        ConnectBtns.configureSchemaEventPreviewResult().should('be.visible');

        if (adapterConfiguration.autoAddTimestamp) {
            ConnectEventSchemaUtils.addTimestampProperty();
        }

        ConnectBtns.configureSchemaNextBtn().click();
    }

    public static configureDimensionProperties(
        adapterConfiguration: AdapterInput,
    ) {
        if (adapterConfiguration.dimensionProperties.length > 0) {
            adapterConfiguration.dimensionProperties.forEach(
                dimensionPropertyName => {
                    ConnectEventSchemaUtils.markPropertyAsDimension(
                        dimensionPropertyName,
                    );
                },
            );
        }
    }

    public static manageEditedAdapter(newName: string, assetNameList = []) {
        ConnectBtns.adapterConfigurationOptions().click();
        ConnectBtns.manageAdapter().click();

        ConnectBtns.managedResourceName().clear().type(newName);
        ConnectBtns.managedResourceName().should('have.value', newName);

        if (assetNameList.length > 0) {
            cy.get('mat-tree.asset-tree', { timeout: 10000 }).should('exist');
            assetNameList.forEach(assetName => {
                this.selectAssetTreeNode(assetName);
            });
        }

        ConnectBtns.manageResourceSave().click();
        ConnectBtns.manageResourceSave().should('not.exist');
    }

    public static addMachineDataSimulator(
        name: string,
        persist: boolean = false,
        waitingTime: string = '1000',
    ) {
        const builder = AdapterBuilder.create('Machine_Data_Simulator')
            .setName(name)
            .setTimestampProperty('timestamp')
            .addInput('input', 'wait-time-ms', waitingTime);

        if (persist) {
            builder.setTimestampProperty('timestamp').setStoreInDataLake();
        }

        ConnectUtils.testAdapter(builder.build());
    }

    public static goToNewAdapterPage() {
        cy.dataCy('connect-create-new-adapter-button').click();
    }

    public static selectAdapter(name: string) {
        ConnectBtns.createCatalogAdapter(name).click();
    }

    public static configureAdapter(adapterInput: AdapterInput) {
        StaticPropertyUtils.input(adapterInput.adapterConfiguration);

        this.configureFormat(adapterInput);

        ConnectUtils.finishAdapterSettings();
    }

    /**
     * Clicks next on the adapter settings page
     */
    public static finishAdapterSettings() {
        ConnectBtns.adapterSettingsNextBtn().should('not.be.disabled');
        ConnectBtns.adapterSettingsNextBtn().click();
    }

    public static configureFormat(adapterInput: AdapterInput) {
        if (adapterInput.format) {
            cy.dataCy('format-' + adapterInput.format) // Find the element with the data-cy attribute
                .within(() => {
                    cy.get('.mdc-radio').click();
                });

            StaticPropertyUtils.input(adapterInput.formatConfiguration);
        }

        // For file adapters, wait until the file selection state is rendered to reduce test flakiness.
        // Scroll it into view first, since additional format options (e.g. the decimal separator)
        // can push this element into a scrollable area.
        if (adapterInput?.adapterType === 'File_Stream') {
            ConnectBtns.fileInputSelected()
                .scrollIntoView()
                .should('be.visible');
        }
    }

    public static finishEventSchemaConfiguration() {
        ConnectBtns.configureSchemaNextBtn().should('not.be.disabled').click();
    }

    public static finishConfigureFieldsConfiguration() {
        ConnectUtils.eventSchemaWithFieldsShouldBeVisible();
        ConnectBtns.configureFieldsNextBtn().should('not.be.disabled').click();
    }

    public static refreshEventSchema() {
        ConnectBtns.refreshSchemaBtn().click();
        ConnectBtns.configureFieldsNextBtn().should('not.be.disabled');
    }

    /**
     * Confirms the 'Event Transformation Configuration has changed' dialog on
     * the configure fields step and waits until the fields have been reloaded.
     * The reload replaces every field row, so interacting with a row before it
     * has finished detaches the element under the cursor.
     */
    public static confirmRefreshFieldsDialog() {
        SharedUtils.confirmDialogVisible();
        cy.intercept('POST', /\/connect\/master\/guess\/schema$/).as(
            'guessSchema',
        );
        SharedBtns.confirmDialogConfirmBtn().click();
        cy.wait('@guessSchema');
        ConnectBtns.configureFieldsLoadingMessage().should('not.exist');
        ConnectUtils.eventSchemaWithFieldsShouldBeVisible();
    }

    public static stopAdapterAndWaitForStateTransition() {
        ConnectBtns.stopAdapter().should('be.visible').click();
        ConnectBtns.startAdapter().should('be.visible');
        ConnectBtns.adapterOperationInProgressSpinner().should('not.exist');
    }

    public static eventSchemaWithFieldsShouldBeVisible() {
        ConnectBtns.eventPropertyRow().should('have.length.at.least', 1);
    }

    public static startAdapter(
        adapterInput: AdapterInput,
        noLiveDataView = false,
        adapterStartFails = false,
        addToAsset = false,
        assetNameList = [],
    ) {
        // Set adapter name
        ConnectBtns.adapterNameInput().type(adapterInput.adapterName);

        if (adapterInput.storeInDataLake) {
            cy.dataCy('add-output-sink').click();
            cy.get(
                '[data-cy="output-sink-org.apache.streampipes.sinks.internal.jvm.dataset"]',
            ).click();
            cy.dataCy('db_measurement').should(
                'have.value',
                adapterInput.adapterName,
            );
            cy.dataCy('timestamp_mapping').click();
            cy.contains('mat-option', adapterInput.timestampProperty).click();
            cy.dataCy('sp-element-configuration-save').click();
            cy.dataCy('output-sink-row').should('be.visible');
        }

        //add the Adapter to an Asset

        if (addToAsset) {
            this.addToAsset(assetNameList);
        }

        if (adapterInput.startAdapter) {
            ConnectBtns.storeAndStartNewAdapter().click();
        } else {
            ConnectBtns.storeNewAdapter().click();
        }

        if (adapterStartFails) {
            cy.dataCy('sp-exception-details', {
                timeout: 60000,
            }).should('be.visible');
        } else {
            if (adapterInput.startAdapter && !noLiveDataView) {
                cy.dataCy('sp-connect-adapter-success-live-preview', {
                    timeout: 60000,
                }).should('be.visible');
            } else {
                cy.dataCy('sp-connect-adapter-success-added', {
                    timeout: 60000,
                }).should('be.visible');
            }
        }

        this.closeAdapterPreview();
    }

    public static addToAsset(assetNameList = []) {
        ConnectBtns.showAssetCheckbox().click();
        cy.get('mat-tree.asset-tree', { timeout: 10000 }).should('exist');

        assetNameList.forEach(assetName => {
            this.selectAssetTreeNode(assetName);
        });
    }

    public static editAsset(assetNameList = []) {
        cy.get('mat-tree.asset-tree', { timeout: 10000 }).should('exist');

        assetNameList.forEach(assetName => {
            this.selectAssetTreeNode(assetName);
        });
    }

    private static selectAssetTreeNode(assetName: string) {
        const assetHierarchy = assetName.split('.');
        const lastElement = assetHierarchy[assetHierarchy.length - 1];
        const firstElements = assetHierarchy.slice(0, -1);

        firstElements.forEach(el => {
            cy.get('body').then($body => {
                const toggleSelector = `[data-cy="toggle-${el}"]`;

                if ($body.find(toggleSelector).length > 0) {
                    cy.dataCy(`toggle-${el}`).click();
                } else {
                    cy.get('mat-tree.asset-tree')
                        .find('.mat-tree-node')
                        .contains(el)
                        .click();
                }
            });
        });

        if (firstElements.length === 0) {
            this.expandCollapsedAssetTreeNodes();
        }

        cy.get('mat-tree.asset-tree')
            .find('.mat-tree-node')
            .contains(lastElement)
            .click();
    }
    private static expandCollapsedAssetTreeNodes() {
        cy.get('mat-tree.asset-tree').then($tree => {
            const collapsedToggles = $tree
                .find('[data-cy^="toggle-"]')
                .toArray()
                .filter(
                    toggle => toggle.getAttribute('aria-expanded') === 'false',
                );

            if (collapsedToggles.length === 0) {
                return;
            }

            cy.wrap(collapsedToggles).each(toggle => {
                cy.wrap(toggle).click();
            });
        });
    }

    public static closeAdapterPreview() {
        cy.dataCy('close-adapter-started-dialog-button').click();
        cy.dataCy('all-adapters-table', { timeout: 10000 }).should(
            'be.visible',
        );
    }

    public static deleteAdapter(adapterName: string) {
        // Delete adapter
        this.goToConnect();

        GeneralUtils.openMenuForRow(adapterName);
        ConnectBtns.deleteAdapter().should('have.length', 1);
        this.clickDelete();
        cy.dataCy('adapter-deletion-in-progress', { timeout: 10000 }).should(
            'be.visible',
        );
        ConnectBtns.deleteAdapter().should('have.length', 0);
    }

    public static deleteAdapterAndAssociatedPipelines(switchUserCheck = false) {
        // Delete adapter and associated pipelines
        this.goToConnect();
        ConnectBtns.openActionsMenu('simulator');
        cy.dataCy('delete-adapter').should('have.length', 1);
        this.clickDelete();
        ConnectBtns.deleteAdapterAndAssociatedPipelineConfirmation().should(
            'be.visible',
        );
        ConnectBtns.deleteAdapterAndAssociatedPipelineConfirmation().click();
        cy.dataCy('adapter-deletion-in-progress', { timeout: 10000 }).should(
            'be.visible',
        );
        if (switchUserCheck) {
            UserUtils.switchUser(
                UserUtils.userWithAdapterAndPipelineAdminRights,
            );
        }
        this.checkAdapterAndAssociatedPipelinesDeleted();
    }

    public static clickDelete() {
        ConnectBtns.deleteAdapter().click();
        ConnectBtns.deleteAdapterConfirmationButton().click();
    }

    public static checkAdapterAndAssociatedPipelinesDeleted() {
        this.goToConnect();
        ConnectBtns.deleteAdapter().should('have.length', 0);
        PipelineUtils.goToPipelines();
        ConnectBtns.deleteAdapter().should('have.length', 0);
    }

    public static setUpPreprocessingRuleTest(
        overwriteTimestamp: boolean,
        adapterConfigurationBuilder?: AdapterBuilder,
    ): AdapterInput {
        if (!adapterConfigurationBuilder) {
            adapterConfigurationBuilder = AdapterBuilder.create('File_Stream')
                .setStoreInDataLake()
                .setTimestampProperty('timestamp')
                .addProtocolInput(
                    'radio',
                    'speed',
                    'fastest_\\(ignore_original_time\\)',
                )
                .addProtocolInput('radio', 'replayonce', 'yes')
                .setName('Adapter to test rules')
                .setFormat('csv')
                .addFormatInput('input', ConnectBtns.csvDelimiter(), ';')
                .addFormatInput('checkbox', ConnectBtns.csvHeader(), 'check')
                .addFormatInput(
                    'input',
                    ConnectBtns.csvDecimalSeparator(),
                    '.',
                );
        }

        if (overwriteTimestamp) {
            adapterConfigurationBuilder.addProtocolInput(
                'checkbox',
                'replaceTimestamp',
                'check',
            );
        }

        const adapterConfiguration = adapterConfigurationBuilder.build();

        ConnectUtils.goToConnect();
        ConnectUtils.goToNewAdapterPage();
        ConnectUtils.selectAdapter(adapterConfiguration.adapterType);
        ConnectUtils.configureAdapter(adapterConfiguration);

        ConnectBtns.configureSchemaEventPreviewOriginal().should('be.visible');
        ConnectBtns.scriptActiveToggle().click();

        return adapterConfiguration;
    }

    public static startAndValidateAdapter(
        adapterName: string,
        amountOfProperties: number,
    ) {
        ConnectBtns.startAdapter().should('not.be.disabled');

        ConnectBtns.startAdapter().click();
        ConnectBtns.stopAdapter().should('be.visible');
        ConnectBtns.adapterOperationInProgressSpinner().should('not.exist');

        ConnectUtils.validateEventsInPreview(adapterName, amountOfProperties);
    }

    public static getLivePreviewValue(runtimeName: string) {
        return cy.dataCy(`live-preview-value-${runtimeName}`, {
            timeout: 10000,
        });
    }

    /**
     * Waits until the live preview shows a numeric value close to the expected one.
     */
    public static livePreviewValueShouldBeCloseTo(
        runtimeName: string,
        expected: number,
        delta = 1e-6,
    ) {
        ConnectUtils.getLivePreviewValue(runtimeName).should($value => {
            expect(parseFloat($value.text().trim())).to.be.closeTo(
                expected,
                delta,
            );
        });
    }

    public static openAdapterDetails(adapterName: string) {
        ConnectUtils.goToConnect();
        GeneralUtils.openMenuForRow(adapterName);
        ConnectBtns.detailsAdapter().click();
    }

    public static replaceAdapterScript(script: string) {
        // Ensure that the script is loaded
        ConnectBtns.configureSchemaScriptEditor().should(
            'contain.text',
            'out.collect(event);',
        );

        const scriptWithPrefix = script.startsWith(
            ConnectUtils.TRANSFORMATION_SCRIPT_PREFIX,
        )
            ? script
            : `${ConnectUtils.TRANSFORMATION_SCRIPT_PREFIX}${script}${ConnectUtils.TRANSFORMATION_SCRIPT_SUFFIX}`;

        ConnectBtns.setConfigureSchemaScriptEditorValue(scriptWithPrefix);

        ConnectBtns.configureSchemaScriptEditor().should(
            'contain.text',
            'out.collect(event);',
        );
        ConnectBtns.configureSchemaScriptEditor().should('contain.text', '}');
    }

    public static uploadSampleEvent(samplePayload: string) {
        ConnectBtns.uploadSampleBtn().click();
        ConnectBtns.uploadSampleDialogTextarea()
            .should('be.visible')
            .clear()
            .type(samplePayload, { parseSpecialCharSequences: false });
        ConnectBtns.uploadSampleDialogSubmitBtn()
            .should('not.be.disabled')
            .click();
    }

    public static addScriptAsScriptTemplate(
        templateName: string,
        script: string,
    ) {
        ConnectUtils.replaceAdapterScript(script);
        ConnectBtns.scriptActionsBtn().click();
        ConnectBtns.addScriptTemplateBtn().click();

        ConnectBtns.scriptTemplateName().type(templateName);
        ConnectBtns.saveScriptTemplateBtn().click();
    }

    public static useScriptTemplate(templateName: string) {
        ConnectBtns.useScriptTemplateBtn().click();
        ConnectBtns.selectScriptTemplateDropDown().click();
        cy.get('mat-option').contains('span', templateName).click();
        ConnectBtns.saveSelectScriptTemplateBtn().click();
    }

    public static deleteScriptTemplate(templateName: string) {
        ConnectBtns.useScriptTemplateBtn().click();
        ConnectBtns.selectScriptTemplateDropDown().click();
        cy.get('mat-option').contains('span', templateName).click();
        ConnectBtns.deleteScriptTemplateBtn().click();
    }

    public static validateEventsInPreview(
        adapterName: string,
        amountOfProperties: number,
    ) {
        // View data
        ConnectBtns.openActionsMenu(adapterName);
        ConnectBtns.detailsAdapter().click();

        // Validate resulting event
        cy.dataCy('sp-connect-adapter-success-live-preview', {
            timeout: 20000,
        }).should('be.visible');

        cy.get('tr.mat-mdc-row', { timeout: 10000 }).should(
            'have.length',
            amountOfProperties,
        );

        cy.dataCy('live-preview-table-no-data', { timeout: 30000 }).should(
            'not.exist',
        );
    }

    public static restartAdapter(adapterName: string, waitTime = 2000) {
        cy.wait(waitTime);

        ConnectUtils.goToConnect();
        ConnectBtns.stopAdapter().click();
        ConnectBtns.adapterOperationInProgressSpinner().should('not.exist');

        cy.wait(waitTime);

        ConnectBtns.startAdapter().click();
        ConnectBtns.adapterOperationInProgressSpinner().should('not.exist');

        cy.wait(waitTime);
    }

    /**
     * Validates the event schema for an adapter by checking the amount of properties
     * and the runtime names of the event properties
     * @param runtimeNames runtime names of the event properties
     * @param adapterName name of the adapter
     */
    public static validateEventSchema(
        adapterName: string,
        runtimeNames: string[],
    ) {
        ConnectUtils.goToConnect();
        GeneralUtils.openMenuForRow(adapterName);
        ConnectBtns.detailsAdapter().click();

        cy.get('tr.mat-mdc-row').should('have.length', runtimeNames.length);

        runtimeNames.forEach(name => {
            cy.get('td.mat-column-runtimeName').contains(name).should('exist');
        });
    }

    public static tearDownPreprocessingRuleTest(
        adapterConfiguration: AdapterInput,
        expectedFile: string,
        ignoreTime: boolean,
        waitTime = 1000,
    ) {
        ConnectUtils.startAdapter(adapterConfiguration, true);
        ConnectUtils.restartAdapter(adapterConfiguration.adapterName, waitTime);

        // Wait till data is stored
        cy.wait(waitTime);

        ChartUtils.checkResults(
            'Adapter to test rules',
            expectedFile,
            ignoreTime,
        );
    }

    public static allAdapterActionsDialog() {
        // Click next
        cy.dataCy('all-adapters-action-next-button').click();
        // Wait for the adapters to start/stop
        cy.wait(2000);
        // Close dialog
        cy.dataCy('all-adapters-action-next-button').click();
    }

    public static validateAdapterIsRunning() {
        ConnectUtils.goToConnect();
        ConnectBtns.startAdapter().should('have.length', 0);
        ConnectBtns.stopAdapter().should('have.length', 1);
    }

    public static validateAdapterIsStopped() {
        ConnectUtils.goToConnect();
        ConnectBtns.startAdapter().should('have.length', 1);
        ConnectBtns.stopAdapter().should('have.length', 0);
    }

    public static checkAmountOfAdapters(amount: number) {
        ConnectUtils.goToConnect();
        if (amount === 0) {
            // The wait is needed because the default value is the no-table-entries element.
            // It must be waited till the data is loaded. Once a better solution is found, this can be removed.
            cy.wait(1000);
            cy.dataCy('no-table-entries').should('be.visible');
        } else {
            ConnectBtns.moreOptions().should('have.length', amount);
        }
    }
}
