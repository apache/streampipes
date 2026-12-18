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

import { PipelineBuilder } from '../../support/builder/PipelineBuilder';
import { PipelineElementBuilder } from '../../support/builder/PipelineElementBuilder';
import { ConnectUtils } from '../../support/utils/connect/ConnectUtils';
import { ConnectBtns } from '../../support/utils/connect/ConnectBtns';
import { PipelineUtils } from '../../support/utils/pipeline/PipelineUtils';
import { PipelineBtns } from '../../support/utils/pipeline/PipelineBtns';
import { ChartUtils } from '../../support/utils/chart/ChartUtils';
import { ChartBtns } from '../../support/utils/chart/ChartBtns';
import { SharedUtils } from '../../support/utils/shared/SharedUtils';
import { SharedBtns } from '../../support/utils/shared/SharedBtns';
import { CompactAdapterUtils } from '../../support/utils/connect/CompactAdapterUtils';

describe('Test adapter updates with data lake schema changes', () => {
    const adapterName = 'Test';
    const chartName = 'Chart Density';

    beforeEach('Setup Test', () => {
        cy.initStreamPipesTest();
    });

    it('links a failed managed output to its adapter after a field type change', () => {
        createAdapter();
        changeDensityType();

        PipelineBtns.startPipeline().should('be.visible');
        checkDensityNotification();
        PipelineBtns.managingResourceLink().click();
        cy.url().should('include', '#/connect/details/');
    });

    it('offers manual repair for an independent pipeline after a field type change', () => {
        createAdapter(false);
        PipelineUtils.addPipeline(
            PipelineBuilder.create('Density pipeline')
                .addSource('test')
                .addSink(
                    PipelineElementBuilder.create('dataset')
                        .addInput('input', 'db_measurement', 'density_data')
                        .build(),
                )
                .build(),
        );
        changeDensityType();

        PipelineBtns.pipelineSyncProblemIcon().should('be.visible');
        checkDensityNotification();
        PipelineBtns.pipelineSyncProblemIcon().click();
        PipelineBtns.pipelineMeasurementUpdateDialog().should('be.visible');
        PipelineBtns.measurementUpdateDialogEditPipelineBtn().click();

        PipelineBtns.savePipelineBtn().click();
        PipelineBtns.pipelineStartedError();
    });

    it('Test adapter update with a chart field deletion', () => {
        createAdapter();
        addTableChart(adapterName);

        updateAdapterTransformationScript(
            'delete event.density;\n out.collect(event);\n',
        );

        ConnectBtns.adapterEditWarning().should('be.visible');
        ConnectBtns.adapterChartEditWarning().contains(chartName);
        ConnectBtns.adapterChartEditWarning().contains('density');
        ConnectBtns.updateAndMigratePipelines().click();
        ConnectBtns.connectAdapterAddedSuccessfully().should('be.visible');
        ConnectUtils.closeAdapterPreview();

        ChartUtils.goToDataset();
        ChartBtns.chartSyncProblemIcon().should('be.visible');
        ChartBtns.chartSyncProblemIcon().click();

        ChartBtns.chartRequiresAttentionWarning().should('be.visible');
        ChartBtns.chartRequiresAttentionWarning().contains('density');
    });

    it('Test adapter update with an added field', () => {
        createAdapter();
        addTableChart(adapterName);

        updateAdapterTransformationScript(
            'event.adapter_added = 1;\n out.collect(event);\n',
        );

        ConnectBtns.adapterManualPipelineMigrationWarning().should('not.exist');
        ConnectBtns.adapterChartEditWarning().should('not.exist');
        ConnectBtns.updateAndMigratePipelines().click();
        ConnectBtns.connectAdapterAddedSuccessfully().should('be.visible');
        ConnectUtils.closeAdapterPreview();

        PipelineUtils.goToPipelines();
        PipelineBtns.statusPipeline().should('be.visible');
        PipelineBtns.pipelineSyncProblemIcon().should('not.exist');
        PipelineBtns.pipelineWarningIcon().should('not.exist');

        ChartUtils.goToDataset();
        ChartBtns.chartSyncProblemIcon().should('not.exist');
    });

    function changeDensityType() {
        updateAdapterTransformationScript(
            'event.density = "test";\n out.collect(event);\n',
        );

        ConnectBtns.adapterEditWarning().should('be.visible');
        ConnectBtns.adapterManualPipelineMigrationWarning().should(
            'be.visible',
        );

        ConnectBtns.adapterChartEditWarning().should('not.exist');
        ConnectBtns.updateAndMigratePipelines().click();
        ConnectBtns.connectAdapterAddedSuccessfully().should('be.visible');
        ConnectUtils.closeAdapterPreview();

        PipelineUtils.goToPipelines();
    }

    function checkDensityNotification() {
        PipelineBtns.pipelineWarningIcon().should('be.visible');

        PipelineBtns.pipelineWarningIcon().click();
        PipelineBtns.pipelineNotification().contains(
            'density (http://www.w3.org/2001/XMLSchema#float -> http://www.w3.org/2001/XMLSchema#string)',
        );
        PipelineBtns.acknowledgePipelineNotification().click();
    }

    function updateAdapterTransformationScript(script: string) {
        ConnectUtils.goToConnect();
        ConnectBtns.openActionsMenu(adapterName);
        ConnectBtns.editAdapter().click();

        ConnectBtns.adapterSettingsNextBtn().click();
        ConnectBtns.scriptActiveToggle().click();
        ConnectUtils.replaceAdapterScript(script);
        ConnectBtns.configureSchemaRunScriptBtn().click();

        ConnectBtns.configureSchemaNextBtn().click();
        SharedUtils.confirmDialogVisible();
        SharedBtns.confirmDialogConfirmBtn().click();

        ConnectUtils.finishConfigureFieldsConfiguration();
        ConnectBtns.storeAndRestartRunningAdapter().click();
    }

    function addTableChart(measurementName: string) {
        ChartUtils.createTableChart(measurementName, true);
        ChartUtils.saveChartConfiguration(false, false, chartName);
        ChartUtils.checkAmount(1);
    }

    function createAdapter(persist = true) {
        const compactAdapter = CompactAdapterUtils.getMachineDataSimulator()
            .withTimestampProperty('timestamp')
            .setStart();
        if (persist) {
            compactAdapter.setPersist();
        }
        CompactAdapterUtils.storeCompactAdapter(compactAdapter.build());
    }
});
