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

import { beforeEach, describe, expect, it } from 'vitest';
import { DatasetDataEditSession } from './dataset-data-edit-session';
import { DataColumn, DataRow } from './dataset-data.model';

function column(name: string, type: DataColumn['type']): DataColumn {
    return {
        name,
        kind: 'measurement',
        type,
        editable: true,
        replaceable: type === 'string',
    };
}

function row(timestamp: number, values: DataRow['values']): DataRow {
    return {
        id: `${timestamp}`,
        key: { timestamp, dimensions: {} },
        values: { ...values },
    };
}

describe('DatasetDataEditSession', () => {
    const temp = column('temp', 'float');
    const state = column('state', 'string');
    let session: DatasetDataEditSession;
    let rows: DataRow[];

    beforeEach(() => {
        session = new DatasetDataEditSession();
        rows = [
            row(1, { temp: 1.5, state: 'run' }),
            row(2, { temp: 2.5, state: null }),
        ];
    });

    function edit(target: DataRow, col: DataColumn, text: string) {
        session.startEditing(target, col);
        session.editedCell.text = text;
        session.commitEditing();
    }

    it('collects changed values and shows them instead of the stored ones', () => {
        edit(rows[0], temp, '7');
        edit(rows[0], state, 'stop');

        expect(session.pendingChangeCount).toBe(2);
        expect(session.changedRowCount).toBe(1);
        expect(session.isChanged(rows[0], temp)).toBe(true);
        expect(session.cellValue(rows[0], temp)).toBe(7);
        expect(rows[0].values['temp']).toBe(1.5);
        expect(session.updates(rows)).toEqual([
            { key: rows[0].key, values: { temp: 7, state: 'stop' } },
        ]);
    });

    it('drops a change when the stored value is entered again', () => {
        edit(rows[0], temp, '7');
        edit(rows[0], temp, '1.5');

        expect(session.pendingChangeCount).toBe(0);
        expect(session.hasUnsavedChanges()).toBe(false);
    });

    it('keeps a cell with an invalid value open and blocks the next cell', () => {
        edit(rows[0], temp, 'warm');

        expect(session.editedCell.invalid).toBe(true);
        expect(session.startEditing(rows[1], temp)).toBe(false);
        expect(session.isEditing(rows[0], temp)).toBe(true);
        expect(session.hasUnsavedChanges()).toBe(true);

        session.cancelEditing();
        expect(session.hasUnsavedChanges()).toBe(false);
    });

    it('takes saved changes over into the rows', () => {
        edit(rows[1], state, 'idle');

        session.applySavedChanges(rows);

        expect(rows[1].values['state']).toBe('idle');
        expect(session.pendingChangeCount).toBe(0);
    });

    it('selects rows and forgets deleted ones', () => {
        session.toggleAllRows(rows, true);
        expect(session.allRowsSelected(rows)).toBe(true);
        session.toggleRow(rows[0], false);
        expect(session.selectedRows(rows)).toEqual([rows[1]]);

        edit(rows[1], temp, '9');
        session.forgetRows([rows[1]]);

        expect(session.selectedRowIds.size).toBe(0);
        expect(session.pendingChangeCount).toBe(0);
    });

    it('reset drops changes, selection and the edited cell', () => {
        edit(rows[0], temp, '7');
        session.toggleRow(rows[0], true);
        session.startEditing(rows[1], temp);

        session.reset();

        expect(session.hasUnsavedChanges()).toBe(false);
        expect(session.selectedRowIds.size).toBe(0);
        expect(session.editedCell).toBeNull();
    });
});
