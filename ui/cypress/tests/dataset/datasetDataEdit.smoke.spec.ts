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

import { UserRole } from '../../../src/app/core/auth/user-role.enum';
import { User } from '../../support/model/User';
import { UserUtils } from '../../support/utils/UserUtils';
import { DatasetBtns } from '../../support/utils/dataset/DatasetBtns';
import { DatasetSeedUtils } from '../../support/utils/dataset/DatasetSeedUtils';
import { DatasetUtils } from '../../support/utils/dataset/DatasetUtils';

describe('Edit the data of a dataset', () => {
    const datasetName = 'editable-dataset';
    const headers = ['timestamp', 'machine', 'state', 'temperature'];
    // One event per minute, all older than 15 minutes; the table shows the latest first.
    const firstTimestamp = Date.now() - 2 * 60 * 60 * 1000;
    const events = [
        ['m1', 'running', '20.5'],
        ['m1', 'error_E42', '21.5'],
        ['m2', 'running', '30.5'],
        ['m2', 'error_E42', '31.5'],
        ['m3', 'idle', '40.5'],
        ['m3', 'running', '41.5'],
    ];
    const rows = events.map((event, index) => [
        `${firstTimestamp + index * 60 * 1000}`,
        ...event,
    ]);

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
                state: { runtimeType: 'STRING' },
                temperature: { runtimeType: 'FLOAT' },
            },
        });
    });

    it('Shows the edit functions to the admin', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.expectDataRowCount(6);
        DatasetBtns.dataEditBar().should('be.visible');
        DatasetBtns.dataSaveChanges().should('be.visible');
        DatasetBtns.dataDeleteRows().should('be.visible');
        DatasetBtns.dataOpenReplace().should('be.visible');
        DatasetBtns.dataRowCheckboxes().should('have.length', 6);
    });

    it('Hides the edit functions from a user without write access', () => {
        const reader: User = UserUtils.createUser(
            'datasetReader',
            UserRole.ROLE_PIPELINE_USER,
        );
        DatasetUtils.authorizeUserOnDataset(datasetName, reader.email);

        UserUtils.switchUser(reader);
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.expectDataRowCount(6);
        DatasetBtns.dataEditBar().should('not.exist');
        DatasetBtns.dataRowCheckboxes().should('not.exist');
        DatasetBtns.dataCell(0, 'temperature').dblclick();
        DatasetBtns.dataCellInput().should('not.exist');
    });

    it('Filters the events by a condition', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.applyDataFilter('temperature', '>', '35');

        DatasetUtils.expectDataColumnValues('temperature', ['41.5', '40.5']);
        DatasetBtns.dataActiveFilters()
            .should('have.length', 1)
            .and('contain.text', 'temperature > 35');

        DatasetBtns.dataResetFilters().click();

        DatasetUtils.expectDataRowCount(6);
        DatasetBtns.dataActiveFilters().should('not.exist');
    });

    it('Filters the events by text in a string column', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.applyDataFilter('state', 'contains', 'E42');

        DatasetUtils.expectDataColumnValues('state', [
            'error_E42',
            'error_E42',
        ]);
    });

    it('Filters the events by time range', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.selectDataTimeRange('last-15-minutes');
        DatasetBtns.dataEmptyState().should('be.visible');

        DatasetUtils.selectDataTimeRange('last-day');
        DatasetUtils.expectDataRowCount(6);

        DatasetUtils.selectDataTimeRange('all-data');
        DatasetUtils.expectDataRowCount(6);
    });

    it('Changes individual values', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.editDataCell(0, 'temperature', '99.5');
        DatasetUtils.editDataCell(1, 'state', 'maintenance');
        DatasetUtils.saveDataChanges();

        cy.reload();
        DatasetUtils.expectDataRowCount(6);
        DatasetUtils.expectDataCell(0, 'temperature', '99.5');
        DatasetUtils.expectDataCell(0, 'state', 'running');
        DatasetUtils.expectDataCell(1, 'state', 'maintenance');
        DatasetUtils.expectDataCell(1, 'temperature', '40.5');
    });

    it('Rejects a value that does not fit the column and discards changes', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.editDataCell(0, 'temperature', 'warm');
        DatasetBtns.dataCellInput().should('be.visible');
        DatasetBtns.dataSaveChanges().should('be.disabled');

        DatasetBtns.dataCellInput().clear().type('50{enter}');
        DatasetUtils.expectDataCell(0, 'temperature', '50');
        DatasetBtns.dataDiscardChanges().click();

        DatasetUtils.expectDataCell(0, 'temperature', '41.5');
        DatasetBtns.dataSaveChanges().should('be.disabled');
    });

    it('Deletes one row', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.selectDataRows(0);
        DatasetUtils.deleteSelectedDataRows();

        DatasetUtils.expectDataRowCount(5);
        cy.reload();
        DatasetUtils.expectDataColumnValues('temperature', [
            '40.5',
            '31.5',
            '30.5',
            '21.5',
            '20.5',
        ]);
    });

    it('Deletes multiple rows', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.selectDataRows(1, 3, 5);
        DatasetUtils.deleteSelectedDataRows();

        DatasetUtils.expectDataRowCount(3);
        cy.reload();
        DatasetUtils.expectDataColumnValues('temperature', [
            '41.5',
            '31.5',
            '21.5',
        ]);
    });

    it('Searches and replaces text in a string column', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.previewReplaceValues('state', 'E42', 'E43');
        DatasetBtns.replaceMatches().should('contain.text', '2');
        DatasetUtils.confirmReplaceValues();

        DatasetUtils.expectDataColumnValues('state', [
            'running',
            'idle',
            'error_E43',
            'running',
            'error_E43',
            'running',
        ]);
    });

    it('Searches and replaces a dimension value', () => {
        DatasetUtils.openDatasetDataTab(datasetName);

        DatasetUtils.previewReplaceValues('machine', 'm1', 'press1', true);
        DatasetBtns.replaceMatches().should('contain.text', '2');
        DatasetUtils.confirmReplaceValues();

        DatasetUtils.expectDataRowCount(6);
        DatasetUtils.expectDataColumnValues('machine', [
            'm3',
            'm3',
            'm2',
            'm2',
            'press1',
            'press1',
        ]);
    });
});
