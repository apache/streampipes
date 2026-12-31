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

import { Injectable } from '@angular/core';
import { DatasetRowUpdate } from '@streampipes/platform-services';
import {
    DataCellValue,
    DataColumn,
    DataRow,
    parseCellInput,
} from './dataset-data.model';

export interface EditedCell {
    row: DataRow;
    column: DataColumn;
    text: string;
    invalid: boolean;
}

/**
 * The unsaved state of the data table: the cell that is being edited, the
 * changed values and the selected rows. The events component provides it, so
 * that the toolbar and the table work on the same state.
 */
@Injectable()
export class DatasetDataEditSession {
    selectedRowIds = new Set<string>();
    editedCell: EditedCell | null = null;
    /** Changed values by row id and column, not yet saved. */
    private pendingChanges = new Map<string, Record<string, DataCellValue>>();

    // ---- editing single values ---------------------------------------------

    isEditing(row: DataRow, column: DataColumn): boolean {
        return (
            this.editedCell?.row.id === row.id &&
            this.editedCell?.column.name === column.name
        );
    }

    /** @returns false when another cell still holds an invalid value */
    startEditing(row: DataRow, column: DataColumn): boolean {
        this.commitEditing();
        if (this.editedCell) {
            return false;
        }
        const value = this.cellValue(row, column);
        this.editedCell = {
            row,
            column,
            text: value === null ? '' : String(value),
            invalid: false,
        };
        return true;
    }

    /** Keeps the cell open when its text is not a value of the column type. */
    commitEditing(): void {
        const cell = this.editedCell;
        if (!cell) {
            return;
        }
        const { row, column } = cell;
        const stored = row.values[column.name];
        if (cell.text === (stored === null ? '' : String(stored))) {
            this.removePendingChange(row.id, column.name);
            this.editedCell = null;
            return;
        }
        const parsed = parseCellInput(column, cell.text);
        if (!parsed.valid) {
            cell.invalid = true;
            return;
        }
        if (parsed.value === stored) {
            this.removePendingChange(row.id, column.name);
        } else {
            const changes = this.pendingChanges.get(row.id) ?? {};
            changes[column.name] = parsed.value;
            this.pendingChanges.set(row.id, changes);
        }
        this.editedCell = null;
    }

    cancelEditing(): void {
        this.editedCell = null;
    }

    private removePendingChange(rowId: string, column: string): void {
        const changes = this.pendingChanges.get(rowId);
        if (!changes) {
            return;
        }
        delete changes[column];
        if (!Object.keys(changes).length) {
            this.pendingChanges.delete(rowId);
        }
    }

    isChanged(row: DataRow, column: DataColumn): boolean {
        const changes = this.pendingChanges.get(row.id);
        return !!changes && column.name in changes;
    }

    /** The value to show: the unsaved change, otherwise the stored value. */
    cellValue(row: DataRow, column: DataColumn): DataCellValue {
        const changes = this.pendingChanges.get(row.id);
        return changes && column.name in changes
            ? changes[column.name]
            : row.values[column.name];
    }

    /** Number of changed values. */
    get pendingChangeCount(): number {
        let count = 0;
        this.pendingChanges.forEach(
            changes => (count += Object.keys(changes).length),
        );
        return count;
    }

    /** Number of rows with at least one changed value. */
    get changedRowCount(): number {
        return this.pendingChanges.size;
    }

    /** Closes the edited cell if its text is valid, then tells whether anything is unsaved. */
    hasUnsavedChanges(): boolean {
        this.commitEditing();
        return this.pendingChanges.size > 0 || !!this.editedCell;
    }

    discardChanges(): void {
        this.pendingChanges.clear();
        this.editedCell = null;
    }

    /** The changed values as updates of the given rows. */
    updates(rows: DataRow[]): DatasetRowUpdate[] {
        return rows
            .filter(row => this.pendingChanges.has(row.id))
            .map(row => ({
                key: row.key,
                values: this.pendingChanges.get(
                    row.id,
                ) as DatasetRowUpdate['values'],
            }));
    }

    /** Takes the changed values over into the rows after they were saved. */
    applySavedChanges(rows: DataRow[]): void {
        rows.forEach(row => {
            const changes = this.pendingChanges.get(row.id);
            if (changes) {
                Object.assign(row.values, changes);
            }
        });
        this.pendingChanges.clear();
    }

    // ---- selecting rows ------------------------------------------------------

    toggleRow(row: DataRow, selected: boolean): void {
        if (selected) {
            this.selectedRowIds.add(row.id);
        } else {
            this.selectedRowIds.delete(row.id);
        }
    }

    toggleAllRows(rows: DataRow[], selected: boolean): void {
        this.selectedRowIds = new Set(selected ? rows.map(row => row.id) : []);
    }

    allRowsSelected(rows: DataRow[]): boolean {
        return rows.length > 0 && this.selectedRowIds.size === rows.length;
    }

    selectedRows(rows: DataRow[]): DataRow[] {
        return rows.filter(row => this.selectedRowIds.has(row.id));
    }

    /** Forgets everything about rows that were deleted. */
    forgetRows(rows: DataRow[]): void {
        rows.forEach(row => {
            this.pendingChanges.delete(row.id);
            this.selectedRowIds.delete(row.id);
            if (this.editedCell?.row.id === row.id) {
                this.editedCell = null;
            }
        });
    }

    reset(): void {
        this.pendingChanges.clear();
        this.selectedRowIds.clear();
        this.editedCell = null;
    }
}
