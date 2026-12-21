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

export class PipelineBtns {
    public static statusPipeline() {
        return cy.dataCy('status-pipeline-green', { timeout: 10000 });
    }

    public static startPipeline() {
        return cy.dataCy('start-pipeline-button');
    }

    public static managingResourceLink() {
        return cy.dataCy('managing-resource-link');
    }

    public static stopPipeline() {
        return cy.dataCy('stop-pipeline-button', { timeout: 10000 });
    }

    public static deletePipeline() {
        return cy.dataCy('delete-pipeline', { timeout: 10000 });
    }
    public static modifyPipeline() {
        return cy.dataCy('modify-pipeline-btn');
    }

    public static clonePipeline() {
        return cy.dataCy('clone-pipeline-btn');
    }

    public static managePipeline(pipelineName: string) {
        const selector = CSS.escape(`open-manage-${pipelineName}`);
        return cy.dataCy(selector);
    }

    public static pipelineOptions() {
        return cy.dataCy('options-pipeline');
    }

    public static managePipelineInEditor() {
        return cy.dataCy('manage-pipeline-btn');
    }

    public static pipelinesToEditor() {
        return cy.dataCy('pipelines-navigate-to-editor');
    }

    public static spPipelineElementSelection() {
        return cy.dataCy('sp-pipeline-element-selection', { timeout: 10000 });
    }

    public static editorAddPipelineElement() {
        return cy.dataCy('sp-editor-add-pipeline-element', { timeout: 10000 });
    }

    public static possibleElementsBtns(dataSourceName) {
        return cy.dataCy('sp-possible-elements-' + dataSourceName, {
            timeout: 10000,
        });
    }

    public static selectCompatibleElementBtn(elementName) {
        if (elementName === 'dataset') {
            return cy
                .get(
                    '[data-cy=sp-compatible-elements-dataset], [data-cy=sp-compatible-elements-data_lake]',
                    { timeout: 10000 },
                )
                .first();
        }

        return cy.dataCy('sp-compatible-elements-' + elementName);
    }

    public static saveElementConfigBtn() {
        return cy.dataCy('sp-element-configuration-save');
    }

    public static savingPipelineModification() {
        return cy.dataCy('saving-pipeline-modification', { timeout: 6000 });
    }

    public static mappingCheckbox(fieldName: string) {
        return cy.dataCy(fieldName).find('.mdc-checkbox');
    }

    public static staticPropertyInput(fieldName: string) {
        return cy.dataCy(fieldName);
    }

    public static outputAddField() {
        return cy.dataCy('add-field');
    }

    public static outputRuntimeName() {
        return cy.dataCy('runtime-name');
    }

    public static outputRuntimeType() {
        return cy.dataCy('runtime-type');
    }

    public static savePipelineBtn() {
        return cy.get(
            'button[data-cy="sp-editor-save-pipeline"], sp-split-button[datacy="sp-editor-save-pipeline"] .split-button__main',
            {
                timeout: 15000,
            },
        );
    }

    public static pipelineCloneModeBtn() {
        return cy.dataCy('pipeline-update-mode-clone');
    }

    public static managedResourceName() {
        return cy.dataCy('managed-resource-name');
    }

    public static editorApplyBtn() {
        return cy.dataCy('sp-editor-apply');
    }

    public static editorSaveBtn() {
        return cy.dataCy('sp-manage-save');
    }

    public static pipelineStartedError() {
        return cy.dataCy('sp-pipeline-started-error', { timeout: 15000 });
    }

    public static pipelineStartedSuccess() {
        return cy.dataCy('sp-pipeline-started', { timeout: 15000 });
    }

    public static updateAndMigratePipeline() {
        return cy.dataCy('btn-update-pipeline-migrate');
    }

    public static pipelineEditWarning() {
        return cy.dataCy('sp-pipeline-edit-warning', { timeout: 60000 });
    }

    public static pipelineMeasurementEditWarning() {
        return cy.dataCy('sp-pipeline-measurement-edit-warning', {
            timeout: 60000,
        });
    }

    public static pipelineChartEditWarning() {
        return cy.dataCy('sp-pipeline-chart-edit-warning', {
            timeout: 60000,
        });
    }

    public static pipelineWarningIcon() {
        return cy.dataCy('pipeline-warning-icon', { timeout: 60000 });
    }

    public static pipelineSyncProblemIcon() {
        return cy
            .dataCy('pipeline-sync-problem-icon', { timeout: 60000 })
            .find('mat-icon');
    }

    public static pipelineNotification() {
        return cy.dataCy('pipeline-notification');
    }

    public static acknowledgePipelineNotification() {
        return cy.dataCy('acknowledge-pipeline-notification-btn');
    }

    public static pipelineMeasurementUpdateDialog() {
        return cy.dataCy('measurement-update-dialog');
    }
    public static measurementUpdateDialogEditPipelineBtn() {
        return cy.dataCy('edit-pipeline-btn');
    }

    public static navigateToPipelineOverview() {
        return cy.dataCy('sp-navigate-to-pipeline-overview', {
            timeout: 15000,
        });
    }

    public static settingsPipelineElementBtn() {
        return cy.dataCy('settings-pipeline-element-button');
    }
    public static pipelineEditorSave() {
        return PipelineBtns.savePipelineBtn();
    }

    public static savePipelineStatusClose() {
        return cy.dataCy('sp-save-pipeline-status-close');
    }
    public static pipelineAssetCheckbox() {
        return cy.dataCy('sp-show-asset-checkbox');
    }

    public static pipelineEditorCancel() {
        return cy.dataCy('sp-editor-cancel');
    }

    public static pipelineIconStandRow() {
        return cy.dataCy('pipeline-element-icon-stand-row');
    }

    public static pipelineHelpBtn() {
        return cy.dataCy('help-button-icon-stand');
    }

    public static selectionToolbar() {
        return cy.dataCy('sp-table-selection-toolbar');
    }

    public static rowCheckbox() {
        return cy.dataCy('sp-table-row-checkbox');
    }

    public static rowCheckboxInput(index: number) {
        return PipelineBtns.rowCheckbox()
            .eq(index)
            .find('input[type="checkbox"]');
    }

    public static multiActionExecute() {
        return cy.dataCy('sp-table-multi-action-execute');
    }

    public static selectNone() {
        return cy.dataCy('sp-table-select-none');
    }

    public static multiActionSelect() {
        return cy.dataCy('sp-table-multi-action-select');
    }

    public static multiActionOptionStop() {
        return cy.dataCy('sp-table-multi-action-option-stop');
    }

    public static selectVisible() {
        return cy.dataCy('sp-table-select-visible');
    }

    public static selectAllCheckboxInput() {
        return cy
            .dataCy('sp-table-select-all-checkbox')
            .find('input[type="checkbox"]');
    }

    public static pipelineNameCells() {
        return cy.dataCy('pipeline-name-cell', { timeout: 10000 });
    }

    public static livePreviewToggle() {
        return cy.dataCy('sp-editor-toggle-live-preview');
    }

    public static livePreviewPanel() {
        return cy.dataCy('sp-live-preview-panel', { timeout: 30000 });
    }

    public static livePreviewClose() {
        return cy.dataCy('sp-live-preview-close');
    }

    /**
     * Status badge below a pipeline element on the canvas, identified by the element name
     * in lower case with underscores, e.g. 'field_renamer'.
     */
    public static livePreviewBadge(elementName: string) {
        return cy.dataCy(`sp-live-preview-badge-${elementName}`, {
            timeout: 30000,
        });
    }

    /** Row of a pipeline element in the live preview panel's element list. */
    public static livePreviewRow(elementName: string) {
        return cy.dataCy(`sp-live-preview-row-${elementName}`);
    }

    public static livePreviewDetailTable() {
        return cy.dataCy('sp-live-preview-detail-table', { timeout: 30000 });
    }

    /** Output values the selected element changed compared to its input. */
    public static livePreviewChangedValues() {
        return cy.dataCy('sp-live-preview-changed-value', { timeout: 30000 });
    }
}
