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
 */

import { DatasetBtns } from '../../support/utils/dataset/DatasetBtns';
import { DatasetSeedUtils } from '../../support/utils/dataset/DatasetSeedUtils';
import { DatasetUtils } from '../../support/utils/dataset/DatasetUtils';
import { SharedBtns } from '../../support/utils/shared/SharedBtns';

describe('Edit the data of a dataset whose stored events do not match the schema', () => {
    const datasetName = 'mismatching-dataset';
    const headers = ['timestamp', 'machine', 'line', 'state', 'temperature'];
    const firstTimestamp = Date.now() - 2 * 60 * 60 * 1000;
    const events = [
        ['m1', 'line-a', 'running', '20.5'],
        ['m1', 'line-b', 'error_E42', '21.5'],
        ['m2', 'line-a', 'running', '30.5'],
        ['m2', 'line-b', 'error_E42', '31.5'],
    ];
    const rows = events.map((event, index) => [
        `${firstTimestamp + index * 60 * 1000}`,
        ...event,
    ]);
    const newestEvent = {
        timestamp: firstTimestamp + 3 * 60 * 1000,
        dimensions: { machine: 'm2' },
    };

    beforeEach('Setup Test', () => {
        cy.initStreamPipesTest();
        DatasetSeedUtils.importCsvData({
            headers,
            rows,
            measurementName: datasetName,
            delimiter: ';',
            timestampColumn: 'timestamp',
            columnOverrides: {
                machine: {
                    runtimeType: 'STRING',
                    propertyScope: 'DIMENSION_PROPERTY',
                },
                line: {
                    runtimeType: 'STRING',
                    propertyScope: 'DIMENSION_PROPERTY',
                },
                state: { runtimeType: 'STRING' },
                temperature: { runtimeType: 'FLOAT' },
            },
        });
    });

    /** The events stay stored with the dimension "line", the schema calls it a measurement. */
    const makeSchemaDifferFromStorage = () =>
        DatasetUtils.changeSchemaPropertyScope(
            datasetName,
            'line',
            'MEASUREMENT_PROPERTY',
        );

    it('Shows no warning while the stored events match the schema', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.expectDataRowCount(4);
        DatasetBtns.dataEditBar().should('be.visible');
        DatasetBtns.dataStorageMismatch().should('not.exist');
    });

    it('Warns about the properties that are stored differently', () => {
        makeSchemaDifferFromStorage();
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.expectDataRowCount(4);
        DatasetBtns.dataStorageMismatch()
            .should('be.visible')
            .and('contain.text', 'line');
        DatasetBtns.dataEditBar().should('be.visible');
    });

    it('Changes a value only after the warning was confirmed', () => {
        makeSchemaDifferFromStorage();
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.editDataCell(0, 'temperature', '99.5');
        DatasetBtns.dataSaveChanges().click();
        SharedBtns.confirmDialog().should('contain.text', 'line');
        SharedBtns.confirmDialogCancelBtn().click();

        DatasetBtns.dataSaveChanges().should('be.enabled');
        cy.reload();
        DatasetUtils.expectDataCell(0, 'temperature', '31.5');

        DatasetUtils.editDataCell(0, 'temperature', '99.5');
        DatasetUtils.saveDataChangesDespiteStorageMismatch();

        DatasetBtns.dataError().should('not.exist');
        cy.reload();
        DatasetBtns.datasetDetailsEventCell('temperature').should(
            'contain.text',
            '99.5',
        );
    });

    it('Deletes a row after the warning was confirmed', () => {
        makeSchemaDifferFromStorage();
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.selectDataRows(0);
        DatasetBtns.dataDeleteRows().click();
        SharedBtns.confirmDialog().should('contain.text', 'line');
        SharedBtns.confirmDialogConfirmBtn().click();

        DatasetUtils.expectDataRowCount(3);
        DatasetBtns.dataError().should('not.exist');
        cy.reload();
        DatasetUtils.expectDataRowCount(3);
    });

    it('Replaces values only after the warning was accepted', () => {
        makeSchemaDifferFromStorage();
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.previewReplaceValues('state', 'E42', 'E43');
        DatasetBtns.replaceMatches().should('contain.text', '2');
        DatasetBtns.replaceStorageMismatch()
            .should('be.visible')
            .and('contain.text', 'line');
        DatasetBtns.replaceConfirm().should('be.disabled');

        DatasetBtns.replaceIgnoreStorageMismatch().check();
        DatasetUtils.confirmReplaceValues();

        DatasetBtns.datasetDetailsEventCell('state').should(
            'contain.text',
            'error_E43',
        );
    });

    it('Refuses a change through the API unless the mismatch is ignored explicitly', () => {
        makeSchemaDifferFromStorage();
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.requestDeleteDataRows(datasetName, [newestEvent]).then(
            response => {
                expect(response.status).to.equal(400);
                expect(JSON.stringify(response.body)).to.contain(
                    'ignoreStorageMismatch',
                );
            },
        );
        cy.reload();
        DatasetUtils.expectDataRowCount(4);

        DatasetUtils.requestDeleteDataRows(
            datasetName,
            [newestEvent],
            true,
        ).then(response => {
            expect(response.status).to.equal(200);
            expect(response.body.storageMismatchIgnored).to.equal(true);
        });
        cy.reload();
        DatasetUtils.expectDataRowCount(3);
    });
});
