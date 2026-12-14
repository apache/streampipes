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

import { ConnectUtils } from '../../support/utils/connect/ConnectUtils';
import { DatasetUtils } from '../../support/utils/dataset/DatasetUtils';
import { ChartUtils } from '../../support/utils/chart/ChartUtils';
import { ChartWidgetTableUtils } from '../../support/utils/chart/ChartWidgetTableUtils';

describe('Rename a dataset', () => {
    const datasetName = 'Machine Data Rename';
    const newDatasetName = 'Renamed machine data';
    const chartName = 'Rename chart';

    beforeEach('Setup Test', () => {
        cy.initStreamPipesTest();
    });

    it('keeps the pipeline and the chart working after a rename', () => {
        // the adapter persists its events with a running dataset pipeline
        ConnectUtils.addMachineDataSimulator(datasetName, true, '100');
        DatasetUtils.goToDatasets();
        DatasetUtils.waitForDatasetNotEmpty(datasetName);

        ChartUtils.goToDataset();
        ChartUtils.createTableChart(datasetName);
        ChartUtils.saveChartConfiguration(false, false, chartName);

        DatasetUtils.getDataset(datasetName).then(dataset => {
            DatasetUtils.openDatasetDetails(datasetName);
            DatasetUtils.expectDatasetDetailsStorageName(dataset.storageName);

            DatasetUtils.renameDataset(datasetName, newDatasetName);

            // the database table keeps its name
            DatasetUtils.openDatasetDetails(newDatasetName);
            DatasetUtils.expectDatasetDetailsName(newDatasetName);
            DatasetUtils.expectDatasetDetailsStorageName(dataset.storageName);

            // the pipeline keeps writing into the renamed dataset
            DatasetUtils.getDatasetEventCount(dataset.elementId).then(count =>
                DatasetUtils.waitForDatasetEventCountAbove(
                    dataset.elementId,
                    count,
                ),
            );

            // the old name is no longer known, the new name is
            DatasetUtils.requestDatasetData(datasetName)
                .its('status')
                .should('eq', 404);
            DatasetUtils.requestDatasetData(newDatasetName)
                .its('status')
                .should('eq', 200);
            DatasetUtils.getDataset(newDatasetName)
                .its('elementId')
                .should('eq', dataset.elementId);
        });

        ChartUtils.goToDataset();
        ChartUtils.editChart(chartName);
        ChartUtils.selectTimeRange(
            new Date(Date.now() - 60 * 60 * 1000),
            ChartUtils.getFutureDate(),
        );
        ChartUtils.expectSelectedDataSet(newDatasetName);
        ChartWidgetTableUtils.chartTableRows().should(
            'have.length.at.least',
            1,
        );
    });
});
