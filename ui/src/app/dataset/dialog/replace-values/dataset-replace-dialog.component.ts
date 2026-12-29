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
    Input,
    OnInit,
    inject,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatDivider } from '@angular/material/divider';
import { MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { MatOption, MatSelect } from '@angular/material/select';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    DatalakeRestService,
    DatasetReplacePreview,
    DatasetReplaceRequest,
} from '@streampipes/platform-services';
import {
    DialogRef,
    FormFieldComponent,
    SpAlertBannerComponent,
    SpSpinnerComponent,
} from '@streampipes/shared-ui';
import { finalize } from 'rxjs';
import {
    DataColumn,
    formatTimestamp,
} from '../../components/dataset-details/dataset-details-events/dataset-data.model';

type ReplaceStep = 'input' | 'preview' | 'done';

/**
 * Replaces text in one column of a dataset in three steps: describe the
 * replacement, check what it would change, run it.
 */
@Component({
    selector: 'sp-dataset-replace-dialog',
    templateUrl: './dataset-replace-dialog.component.html',
    styleUrls: ['./dataset-replace-dialog.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FormsModule,
        MatButton,
        MatCheckbox,
        MatDivider,
        MatFormField,
        MatInput,
        MatRadioGroup,
        MatRadioButton,
        MatSelect,
        MatOption,
        FormFieldComponent,
        SpAlertBannerComponent,
        SpSpinnerComponent,
        TranslatePipe,
    ],
})
export class DatasetReplaceDialogComponent implements OnInit {
    @Input()
    datasetId: string;

    /** Columns whose text can be replaced. */
    @Input()
    columns: DataColumn[] = [];

    /** Time range of the table filter, in epoch milliseconds. */
    @Input()
    startDate?: number;

    @Input()
    endDate?: number;

    /** Properties that the storage holds differently than the schema says. */
    @Input()
    storageMismatches: string[] = [];

    /** The user chose to replace although storage and schema do not match. */
    ignoreStorageMismatch = false;

    step: ReplaceStep = 'input';
    column = '';
    search = '';
    replacement = '';
    wholeValue = false;
    caseSensitive = true;
    limitToTimeRange = false;

    preview: DatasetReplacePreview | null = null;
    changedRows = 0;
    busy = false;
    errorMessage = '';

    private dialogRef = inject(DialogRef<DatasetReplaceDialogComponent>);
    private datalakeRestService = inject(DatalakeRestService);
    private translateService = inject(TranslateService);

    ngOnInit(): void {
        this.column = this.columns[0]?.name ?? '';
        this.limitToTimeRange = this.hasTimeRange;
    }

    get hasTimeRange(): boolean {
        return this.startDate !== undefined || this.endDate !== undefined;
    }

    get timeRangeLabel(): string {
        const from =
            this.startDate !== undefined
                ? formatTimestamp(this.startDate)
                : '…';
        const to =
            this.endDate !== undefined ? formatTimestamp(this.endDate) : '…';
        return `${from} – ${to}`;
    }

    get timeRangeText(): string {
        return this.translateService.instant(
            'Only within the filtered time range ({{range}})',
            { range: this.timeRangeLabel },
        );
    }

    get matchesText(): string {
        return this.translateService.instant(
            '{{count}} events will be changed.',
            { count: this.preview?.matches ?? 0 },
        );
    }

    get samplesText(): string {
        return this.translateService.instant(
            'Showing the first {{count}} examples.',
            { count: this.preview?.samples.length ?? 0 },
        );
    }

    get changedText(): string {
        return this.translateService.instant('{{count}} events were changed.', {
            count: this.changedRows,
        });
    }

    get selectedColumn(): DataColumn | undefined {
        return this.columns.find(column => column.name === this.column);
    }

    get hasStorageMismatch(): boolean {
        return this.storageMismatches.length > 0;
    }

    get storageMismatchText(): string {
        return this.translateService.instant(
            'These properties are stored differently than the schema says: {{properties}}. A change can also affect events that are not shown here.',
            { properties: this.storageMismatches.join(', ') },
        );
    }

    get canReplace(): boolean {
        return (
            !this.busy &&
            !!this.preview?.matches &&
            (!this.hasStorageMismatch || this.ignoreStorageMismatch)
        );
    }

    get canPreview(): boolean {
        return !!this.column && this.search !== '' && !this.busy;
    }

    formatTime(timestamp: number): string {
        return formatTimestamp(timestamp);
    }

    showPreview(): void {
        if (!this.canPreview) {
            return;
        }
        this.busy = true;
        this.errorMessage = '';
        this.datalakeRestService
            .previewDatasetReplace(this.datasetId, this.request())
            .pipe(finalize(() => (this.busy = false)))
            .subscribe({
                next: preview => {
                    this.preview = preview;
                    this.step = 'preview';
                },
                error: error => (this.errorMessage = this.describe(error)),
            });
    }

    backToInput(): void {
        this.step = 'input';
        this.preview = null;
        this.ignoreStorageMismatch = false;
        this.errorMessage = '';
    }

    replace(): void {
        if (!this.canReplace) {
            return;
        }
        this.busy = true;
        this.errorMessage = '';
        this.datalakeRestService
            .replaceDatasetValues(
                this.datasetId,
                this.request(),
                this.hasStorageMismatch && this.ignoreStorageMismatch,
            )
            .pipe(finalize(() => (this.busy = false)))
            .subscribe({
                next: result => {
                    this.changedRows = result.changedRows;
                    this.step = 'done';
                },
                error: error => (this.errorMessage = this.describe(error)),
            });
    }

    close(): void {
        this.dialogRef.close(this.step === 'done');
    }

    private request(): DatasetReplaceRequest {
        return {
            column: this.column,
            search: this.search,
            replacement: this.replacement,
            wholeValue: this.wholeValue,
            caseSensitive: this.caseSensitive,
            startDate: this.limitToTimeRange ? this.startDate : undefined,
            endDate: this.limitToTimeRange ? this.endDate : undefined,
        };
    }

    private describe(error: any): string {
        return (
            error?.error?.notifications?.[0]?.title ??
            error?.error?.message ??
            this.translateService.instant('The change could not be applied.')
        );
    }
}
