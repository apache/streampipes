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

import { PipelineInput } from '../../model/PipelineInput';
import { StaticPropertyUtils } from '../userInput/StaticPropertyUtils';
import { OutputStrategyUtils } from '../OutputStrategyUtils';
import { PipelineElementInput } from '../../model/PipelineElementInput';
import { PipelineBtns } from './PipelineBtns';
import { ConnectUtils } from '../connect/ConnectUtils';
import { PipelineBuilder } from '../../builder/PipelineBuilder';
import { PipelineElementBuilder } from '../../builder/PipelineElementBuilder';
import { GeneralUtils } from '../GeneralUtils';

export class PipelineUtils {
    public static addPipeline(pipelineInput: PipelineInput) {
        PipelineUtils.goToPipelineEditor();

        PipelineUtils.selectDataStream(pipelineInput);

        PipelineUtils.configurePipeline(pipelineInput);

        PipelineUtils.startPipeline(pipelineInput);
    }

    public static addPipelineWithAssetLinks(
        pipelineInput: PipelineInput,
        assetNameList: string[],
    ) {
        PipelineUtils.goToPipelineEditor();

        PipelineUtils.selectDataStream(pipelineInput);

        PipelineUtils.configurePipeline(pipelineInput);

        PipelineUtils.startPipelineWithAssetLinkage(
            pipelineInput,
            assetNameList,
        );
    }

    /**
     * This method adds a sample adapter and pipeline
     */
    public static addSampleAdapterAndPipeline(
        pipelineName = 'Pipeline Test',
        adapterName = 'simulator',
    ) {
        ConnectUtils.addMachineDataSimulator(adapterName);

        const pipelineInput = PipelineBuilder.create(pipelineName)
            .addSource(adapterName)
            .addProcessingElement(
                PipelineElementBuilder.create('field_renamer')
                    .addInput('drop-down', 'convert-property', 'timestamp')
                    .addInput('input', 'field-name', 't')
                    .build(),
            )
            .addSink(
                PipelineElementBuilder.create('dataset')
                    .addInput('input', 'db_measurement', 'demo')
                    .build(),
            )
            .build();

        PipelineUtils.addPipeline(pipelineInput);
    }

    public static editPipeline(pipelineName: string) {
        GeneralUtils.openMenuForRow(pipelineName);
        PipelineBtns.modifyPipeline().first().click();
    }

    public static goToPipelines() {
        cy.visit('#/pipelines');
    }

    public static goToPipelineEditor() {
        // Go to StreamPipes editor
        this.goToPipelines();
        PipelineBtns.pipelinesToEditor().click();
    }

    public static checkDataStreamExists(dataSourceName: string) {
        PipelineBtns.spPipelineElementSelection().should('be.visible');
        PipelineBtns.editorAddPipelineElement().click();
        cy.dataCy(dataSourceName).should('exist');
        cy.dataCy('cancel-pipeline-element-discovery').click();
    }

    public static selectDataStream(pipelineInput: PipelineInput) {
        PipelineUtils.selectDataStreamByName(pipelineInput.dataSource);
    }

    private static selectDataStreamByName(dataSource: string) {
        PipelineBtns.spPipelineElementSelection().should('be.visible');
        PipelineBtns.editorAddPipelineElement().click();
        cy.dataCy(dataSource, { timeout: 10000 }).click();
    }

    /**
     * Opens the editor and connects a configured processor to a data stream,
     * without adding a sink or saving the pipeline.
     */
    public static addDataStreamWithProcessor(
        dataSource: string,
        processingElement: PipelineElementInput,
    ) {
        PipelineUtils.goToPipelineEditor();
        PipelineUtils.selectDataStreamByName(dataSource);
        PipelineUtils.openPossibleElementsMenu(dataSource);
        PipelineUtils.configureProcessingElement(processingElement);
        PipelineUtils.savePipelineElementConfiguration();
    }

    /** Turns on the live preview and waits until the backend has started it. */
    public static openLivePreview() {
        cy.intercept('POST', '**/api/v2/pipeline-preview').as(
            'startLivePreview',
        );
        PipelineBtns.livePreviewToggle().click();
        cy.wait('@startLivePreview', { timeout: 30000 })
            .its('response.statusCode')
            .should('eq', 200);
        PipelineBtns.livePreviewPanel().should('be.visible');
    }

    public static selectLivePreviewElement(elementName: string) {
        PipelineBtns.livePreviewRow(elementName).click();
    }

    /** Closes the live preview panel and checks that the backend released the preview. */
    public static closeLivePreview() {
        cy.intercept('DELETE', '**/api/v2/pipeline-preview/*').as(
            'stopLivePreview',
        );
        PipelineBtns.livePreviewClose().click();
        cy.wait('@stopLivePreview')
            .its('response.statusCode')
            .should('eq', 200);
        PipelineBtns.livePreviewPanel().should('not.exist');
    }

    public static openPossibleElementsMenu(dataSourceName: string) {
        PipelineBtns.possibleElementsBtns(dataSourceName).click();
    }

    public static selectCompatibleElement(elementName: string) {
        PipelineBtns.selectCompatibleElementBtn(elementName).click();
    }

    public static configureProcessingElement(
        processingElement: PipelineElementInput,
    ) {
        this.selectCompatibleElement(processingElement.name);
        StaticPropertyUtils.input(processingElement.config);
        OutputStrategyUtils.input(processingElement.output);
    }

    /**
     * Saves the element configuration and waits until the customize dialog
     * is removed from the DOM. The dialog slides out with an animation and
     * would otherwise cover the pipeline save button for the next click.
     */
    private static savePipelineElementConfiguration() {
        PipelineBtns.saveElementConfigBtn().click();
        PipelineBtns.saveElementConfigBtn().should('not.exist');
    }

    private static configurePipeline(pipelineInput: PipelineInput) {
        this.openPossibleElementsMenu(pipelineInput.dataSource);

        // Select processor
        if (pipelineInput.processingElement) {
            this.configureProcessingElement(pipelineInput.processingElement);

            this.savePipelineElementConfiguration();

            // Select sink
            PipelineBtns.possibleElementsBtns(
                pipelineInput.processingElement.name,
            ).click();
        }

        // Configure sink
        PipelineBtns.selectCompatibleElementBtn(
            pipelineInput.dataSink.name,
        ).click();
        StaticPropertyUtils.input(pipelineInput.dataSink.config);

        // Save sink configuration
        this.savePipelineElementConfiguration();
    }

    public static startPipeline(pipelineInput?: PipelineInput) {
        // Save and start pipeline
        PipelineBtns.savePipelineBtn().click();
        if (pipelineInput) {
            PipelineBtns.managedResourceName().type(pipelineInput.pipelineName);
        }
        PipelineUtils.finalizePipelineStart();
    }

    public static startPipelineWithAssetLinkage(
        pipelineInput?: PipelineInput,
        assetNameList?: string[],
    ) {
        // Save and start pipeline
        PipelineBtns.savePipelineBtn().click();
        if (pipelineInput) {
            PipelineBtns.managedResourceName().type(pipelineInput.pipelineName);
        }
        PipelineUtils.finalizePipelineStart(assetNameList);
    }

    private static addToAsset(assetNameList) {
        PipelineBtns.pipelineAssetCheckbox()
            .find('input[type="checkbox"]')
            .then($checkbox => {
                if (!$checkbox.prop('checked')) {
                    cy.wrap($checkbox).click();
                }
            });

        cy.get('mat-tree.asset-tree', { timeout: 10000 }).should('exist');
        assetNameList.forEach(assetName => {
            console.log(assetName);
            cy.get('mat-tree.asset-tree')
                .find('.mat-tree-node')
                .contains(assetName)
                .click();
        });
    }

    public static addManagedPipelineToAssets(assetNameList: string[]) {
        PipelineUtils.addToAsset(assetNameList);
    }

    public static clonePipeline(
        pipelineName: string,
        newPipelineName?: string,
    ) {
        GeneralUtils.openMenuForRow(pipelineName);
        PipelineBtns.clonePipeline().first().click();
        PipelineBtns.savePipelineBtn().should('be.visible').click();

        if (newPipelineName) {
            PipelineBtns.managedResourceName()
                .should('be.visible')
                .clear()
                .type(newPipelineName);
        }
    }

    public static checkPipelineListed(pipelineName: string) {
        GeneralUtils.checkNameCellsContain(
            PipelineBtns.pipelineNameCells(),
            pipelineName,
        );
    }

    /**
     * Opens the 'Create from existing' flow for a pipeline shown in the overview
     * and asserts the prefilled name of the copy in the save dialog.
     */
    public static createPipelineFromExisting(
        pipelineName: string,
        newName?: string,
    ) {
        GeneralUtils.openMenuForRow(pipelineName);
        PipelineBtns.clonePipeline().first().should('be.visible').click();
        PipelineBtns.savePipelineBtn().should('be.visible').click();

        PipelineBtns.managedResourceName()
            .invoke('val')
            .should('match', GeneralUtils.copyNamePattern(pipelineName));
        if (newName) {
            PipelineBtns.managedResourceName().clear().type(newName);
        }
    }

    public static updatePipeline(newPipelineName: string) {
        PipelineBtns.managedResourceName().type(newPipelineName);
    }

    public static openPipelineManagementInEditor() {
        PipelineBtns.pipelineOptions().click();
        PipelineBtns.managePipelineInEditor().click();
    }

    public static renameManagedPipeline(newPipelineName: string) {
        PipelineBtns.managedResourceName().clear();
        PipelineUtils.updatePipeline(newPipelineName);
    }

    public static applyPipelineManagementChanges() {
        PipelineBtns.editorSaveBtn().click();
    }

    public static finalizePipelineStart(assetNameList?: string[]) {
        if (assetNameList) {
            PipelineUtils.addToAsset(assetNameList);
        }

        PipelineUtils.applyPipelineManagementChanges();
        PipelineUtils.closePipelineSaveStatus();
    }

    public static savePipelineUpdate() {
        PipelineBtns.savePipelineBtn().click();
        PipelineUtils.closePipelineSaveStatus();
        PipelineBtns.pipelinesToEditor().should('exist');
    }

    private static closePipelineSaveStatus() {
        cy.dataCy('sp-pipeline-started', { timeout: 15000 }).should(
            'be.visible',
        );
        PipelineBtns.savePipelineStatusClose().click();
    }

    public static checkAmountOfPipelinesPipeline(amount: number) {
        PipelineUtils.goToPipelines();

        if (amount === 0) {
            // The wait is needed because the default value is the no-table-entries element.
            // It must be waited till the data is loaded. Once a better solution is found, this can be removed.
            cy.wait(1000);
            cy.dataCy('all-pipelines-table')
                .find('[data-cy="no-table-entries"]')
                .should('have.length', 1);
        } else {
            PipelineBtns.statusPipeline().should('have.length', amount);
        }
    }

    public static deletePipeline(pipelineName: string) {
        // Delete pipeline
        PipelineUtils.goToPipelines();
        GeneralUtils.openMenuForRow(pipelineName);
        PipelineBtns.deletePipeline().should('have.length', 1);
        PipelineBtns.deletePipeline().click({ force: true });

        cy.dataCy('sp-pipeline-stop-and-delete').click();
        cy.wait(2000);

        PipelineBtns.deletePipeline().should('have.length', 0);
    }

    public static verifyPipelineName(expectedName: string) {
        PipelineBtns.pipelineNameCells()
            .first()
            .should('contain.text', expectedName);
    }

    public static verifyPipelineCount(expectedCount: number) {
        cy.dataCy('all-pipelines-table', { timeout: 10000 })
            .find('tr')
            .should('have.length', expectedCount + 1);
    }

    public static saveElementAndWaitForCacheUpdate() {
        cy.intercept('POST', '**/pipeline-cache').as('savePipelineCache');
        cy.intercept('POST', '**/pipeline-canvas-cache').as('saveCanvasCache');
        PipelineBtns.saveElementConfigBtn().click();
        for (const alias of [
            '@savePipelineCache',
            '@saveCanvasCache',
        ] as const) {
            cy.wait(alias)
                .its('response.statusCode')
                .should('be.within', 200, 299);
        }
        PipelineBtns.savingPipelineModification().should('not.exist');
    }
}
