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

import {
    ChangeDetectionStrategy,
    Component,
    ElementRef,
    Input,
    inject,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe } from '@ngx-translate/core';
import { SpRangeSelectionDirective } from '@streampipes/shared-ui';
import { DatasetDataEditSession } from '../dataset-data-edit-session';
import {
    DataCellValue,
    DataColumn,
    DataRow,
    TIME_COLUMN,
    formatTimestamp,
} from '../dataset-data.model';

/**
 * The events of a dataset as a table. With edit rights a value is changed by
 * a double-click and rows can be selected; the unsaved state lives in the
 * edit session.
 */
@Component({
    selector: 'sp-dataset-data-table',
    templateUrl: './dataset-data-table.component.html',
    styleUrl: './dataset-data-table.component.scss',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpRangeSelectionDirective,
        MatCheckbox,
        MatIcon,
        MatTooltip,
        FormsModule,
        TranslatePipe,
    ],
})
export class DatasetDataTableComponent {
    private host = inject<ElementRef<HTMLElement>>(ElementRef);
    readonly edits = inject(DatasetDataEditSession);

    @Input({ required: true })
    rows: DataRow[] = [];

    @Input({ required: true })
    columns: DataColumn[] = [];

    /** The user may change the data and the storage supports it. */
    @Input()
    canEdit = false;

    /** No value can be changed while changes are being saved. */
    @Input()
    saving = false;

    isEditable(column: DataColumn): boolean {
        return this.canEdit && column.editable && !this.saving;
    }

    startEditing(row: DataRow, column: DataColumn): void {
        if (!this.isEditable(column) || !this.edits.startEditing(row, column)) {
            return;
        }
        // The input only exists after the next render.
        setTimeout(() =>
            this.host.nativeElement
                .querySelector<HTMLElement>('.cell-input')
                ?.focus(),
        );
    }

    formatValue(column: DataColumn, value: DataCellValue): string {
        if (value === null || value === undefined) {
            return '-';
        }
        return column.name === TIME_COLUMN
            ? formatTimestamp(value as number)
            : String(value);
    }

    cellLabel(row: DataRow, column: DataColumn): string {
        return `${column.name}, ${formatTimestamp(row.key.timestamp)}`;
    }
}
