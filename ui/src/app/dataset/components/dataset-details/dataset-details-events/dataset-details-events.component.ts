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
    OnInit,
    inject,
} from '@angular/core';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatPrefix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    DatalakeQueryParameters,
    FilterExpressionGroup,
    SpQueryResult,
    QuickTimeSelection,
    TimeSettings,
} from '@streampipes/platform-services';
import {
    ConfirmDialogComponent,
    CurrentUserService,
    DialogService,
    PanelType,
    SpAlertBannerComponent,
    SpSecondaryToolbarComponent,
    SpSpinnerComponent,
    TimeRangeSelectorComponent,
    TimeSelectionService,
} from '@streampipes/shared-ui';
import { catchError, finalize, of } from 'rxjs';
import { UserRole } from '../../../../core/auth/user-role.enum';
import { UserPrivilege } from '../../../../core/auth/user-privilege.enum';
import { DatasetReplaceDialogComponent } from '../../../dialog/replace-values/dataset-replace-dialog.component';
import { SpAbstractDatasetDetailsDirective } from '../abstract-dataset-details.directive';
import { SpDatasetDetailsLayoutComponent } from '../dataset-details-layout/dataset-details-layout.component';
import { DatasetDataEditActionsComponent } from './dataset-data-edit-actions/dataset-data-edit-actions.component';
import { DatasetDataEditSession } from './dataset-data-edit-session';
import { DatasetDataFilterComponent } from './dataset-data-filter/dataset-data-filter.component';
import { DatasetDataTableComponent } from './dataset-data-table/dataset-data-table.component';
import {
    DataColumn,
    DataFilter,
    DataRow,
    buildDataColumns,
    emptyDataFilter,
    isFilterComplete,
    mergeOlderRows,
    toDataRows,
    toFilterCondition,
} from './dataset-data.model';

/**
 * Upper bound when no end is chosen (year 2100). The current time is not
 * enough, because events can carry timestamps ahead of the browser clock.
 */
const FAR_FUTURE = 4102444800000;
const ALL_DATA = 'all-data';

/**
 * The data tab of a dataset. It loads the events and applies the changes;
 * the filter panel, the edit actions and the table are components of their
 * own, and the unsaved state is kept in the edit session.
 */
@Component({
    selector: 'sp-dataset-details-events',
    templateUrl: './dataset-details-events.component.html',
    styleUrls: ['./dataset-details-events.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    providers: [DatasetDataEditSession],
    imports: [
        SpDatasetDetailsLayoutComponent,
        SpAlertBannerComponent,
        SpSpinnerComponent,
        SpSecondaryToolbarComponent,
        DatasetDataFilterComponent,
        DatasetDataEditActionsComponent,
        DatasetDataTableComponent,
        MatButton,
        MatIcon,
        MatFormField,
        MatPrefix,
        MatInput,
        TimeRangeSelectorComponent,
        FormsModule,
        TranslatePipe,
    ],
})
export class DatasetDetailsEventsComponent
    extends SpAbstractDatasetDetailsDirective
    implements OnInit
{
    private router = inject(Router);
    private dialog = inject(MatDialog);
    private dialogService = inject(DialogService);
    private translateService = inject(TranslateService);
    private timeSelectionService = inject(TimeSelectionService);
    private currentUserService = inject(CurrentUserService);
    readonly edits = inject(DatasetDataEditSession);

    eventLimit = 100;
    /** The limit the table was loaded with; the field above follows the input. */
    private appliedEventLimit = this.eventLimit;
    /** Counts reloads, so that the answer to an outdated request is ignored. */
    private loadGeneration = 0;
    columns: DataColumn[] = [];
    rows: DataRow[] = [];
    loadingEvents = false;
    loadingOlder = false;
    /** False once a page came back with fewer rows than requested. */
    hasOlderRows = false;
    loadFailed = false;

    /** All data by default; the relative ranges are the ones charts and dashboards offer. */
    quickSelections: QuickTimeSelection[] = [
        {
            label: this.translateService.instant('All data'),
            timeSelectionId: ALL_DATA,
            startTime: () => new Date(0),
            endTime: () => new Date(FAR_FUTURE),
            addDividerAfter: true,
        },
        ...this.timeSelectionService.defaultQuickTimeSelections,
    ];
    timeSettings: TimeSettings = this.allData();
    private appliedTimeSettings: TimeSettings = this.allData();
    /** The filter the table was loaded with. */
    appliedFilter: DataFilter = emptyDataFilter();

    /** The user may write this dataset type and the storage can edit rows. */
    canEdit = false;
    /** Properties that the storage holds differently than the schema says. */
    storageMismatches: string[] = [];
    private maxRowsPerRequest = 1000;
    saving = false;
    errorMessage = '';

    ngOnInit(): void {
        super.onInit();
    }

    onDatasetLoaded(): void {
        this.updateDetailsBreadcrumb('events');
        this.columns = buildDataColumns(this.dataset);
        this.loadEditCapabilities();
        this.loadLatestEvents();
    }

    // ---- loading ---------------------------------------------------------

    loadLatestEvents(): void {
        if (!this.dataset) {
            return;
        }
        const generation = ++this.loadGeneration;
        this.loadingEvents = true;
        this.loadingOlder = false;
        this.loadFailed = false;
        this.resetEditState();
        this.query(this.upperTimeBound())
            .pipe(finalize(() => this.finishLoading(generation)))
            .subscribe(result => {
                if (generation !== this.loadGeneration) {
                    return;
                }
                const rows = toDataRows(result, this.columns);
                this.hasOlderRows = rows.length >= this.eventLimit;
                this.rows = rows;
            });
    }

    /**
     * Pages by time instead of by offset, which stays fast for any position
     * in a large dataset. The oldest timestamp is queried again because
     * several events can share it; known rows are skipped.
     */
    loadOlderEvents(): void {
        if (!this.rows.length || this.loadingOlder) {
            return;
        }
        const oldest = this.rows[this.rows.length - 1].key.timestamp;
        const generation = this.loadGeneration;
        this.loadingOlder = true;
        this.loadFailed = false;
        this.query(oldest + 1)
            .pipe(finalize(() => this.finishLoading(generation, true)))
            .subscribe(result => {
                // A failed request keeps the button, so the page can be retried.
                if (generation !== this.loadGeneration || this.loadFailed) {
                    return;
                }
                const older = toDataRows(result, this.columns);
                const merged = mergeOlderRows(this.rows, older);
                const added = merged.length - this.rows.length;
                this.hasOlderRows = older.length >= this.eventLimit;
                if (added === 0 && this.hasOlderRows) {
                    // A full page of events with one timestamp: step past it.
                    this.skipTimestamp(oldest);
                    return;
                }
                this.rows = merged;
            });
    }

    private skipTimestamp(timestamp: number): void {
        const generation = this.loadGeneration;
        this.loadingOlder = true;
        this.query(timestamp)
            .pipe(finalize(() => this.finishLoading(generation, true)))
            .subscribe(result => {
                // A failed request keeps the button, so the page can be retried.
                if (generation !== this.loadGeneration || this.loadFailed) {
                    return;
                }
                const older = toDataRows(result, this.columns);
                this.hasOlderRows = older.length >= this.eventLimit;
                this.rows = mergeOlderRows(this.rows, older);
            });
    }

    /** A reload in the meantime owns the loading state. */
    private finishLoading(generation: number, older = false): void {
        if (generation !== this.loadGeneration) {
            return;
        }
        if (older) {
            this.loadingOlder = false;
        } else {
            this.loadingEvents = false;
        }
    }

    /**
     * Uses the applied filter, not the draft in the filter panel.
     *
     * @param endExclusive only events before this timestamp are returned
     */
    private query(endExclusive: number) {
        const params: DatalakeQueryParameters = {
            startDate: this.lowerTimeBound(),
            endDate: endExclusive,
            limit: this.eventLimit,
            order: 'DESC',
            missingValueBehaviour: 'empty',
            columns: this.columns
                .filter(column => column.kind !== 'time')
                .map(column => column.name)
                .toString(),
        };
        const filter = this.appliedFilter;
        const filterColumn = this.columns.find(
            column => column.name === filter.column,
        );
        if (isFilterComplete(filter, filterColumn)) {
            const expression: FilterExpressionGroup = {
                type: 'group',
                operator: 'AND',
                children: [toFilterCondition(filter, filterColumn)],
            };
            params.filterExpression = JSON.stringify(expression);
        }
        return this.datalakeRestService
            .getData(this.dataset.elementId, params)
            .pipe(
                catchError(() => {
                    this.loadFailed = true;
                    return of(new SpQueryResult());
                }),
            );
    }

    /** The query bounds are exclusive, the inputs are meant inclusive. */
    private lowerTimeBound(): number {
        return Math.max(this.timeSettings.startTime - 1, 0);
    }

    private upperTimeBound(): number {
        return this.timeSettings.endTime + 1;
    }

    get timeRangeActive(): boolean {
        return this.timeSettings.timeSelectionId !== ALL_DATA;
    }

    onTimeRangeChange(timeSettings: TimeSettings): void {
        if (!this.confirmDiscard()) {
            // the selector already switched; a new object makes it show the old range again
            this.timeSettings = { ...this.appliedTimeSettings };
            return;
        }
        const outOfRange =
            timeSettings.startTime < 0 || timeSettings.endTime > FAR_FUTURE;
        this.timeSettings = outOfRange ? this.allData() : { ...timeSettings };
        this.appliedTimeSettings = { ...this.timeSettings };
        this.loadLatestEvents();
    }

    private allData(): TimeSettings {
        return {
            startTime: 0,
            endTime: FAR_FUTURE,
            timeSelectionId: ALL_DATA,
        };
    }

    onEventLimitChange(value: number): void {
        if (!this.confirmDiscard()) {
            // the input already holds the new number; show the applied one again
            this.eventLimit = this.appliedEventLimit;
            return;
        }
        this.eventLimit = Math.min(Math.max(Number(value) || 1, 1), 2500);
        this.appliedEventLimit = this.eventLimit;
        this.loadLatestEvents();
    }

    /** The filter component asks for a filter; it is applied unless changes are unsaved. */
    onFilterChange(filter: DataFilter): void {
        if (!this.confirmDiscard()) {
            return;
        }
        this.appliedFilter = { ...filter };
        this.loadLatestEvents();
    }

    // ---- changing data -------------------------------------------------------

    private loadEditCapabilities(): void {
        const user = this.currentUserService.getCurrentUser();
        const mayWrite =
            user.roles.indexOf(UserRole.ROLE_ADMIN) > -1 ||
            user.roles.indexOf(UserPrivilege.PRIVILEGE_WRITE_DATASET) > -1;
        if (!mayWrite) {
            return;
        }
        this.datalakeRestService
            .getDatasetEditCapabilities(this.dataset.elementId)
            .pipe(catchError(() => of(null)))
            .subscribe(capabilities => {
                this.canEdit = !!capabilities?.supported;
                this.storageMismatches = capabilities?.storageMismatches ?? [];
                this.maxRowsPerRequest =
                    capabilities?.maxRowsPerRequest ?? this.maxRowsPerRequest;
            });
    }

    discardChanges(): void {
        this.edits.discardChanges();
        this.errorMessage = '';
    }

    saveChanges(): void {
        this.edits.commitEditing();
        if (
            this.edits.editedCell ||
            !this.edits.changedRowCount ||
            this.saving
        ) {
            return;
        }
        if (this.edits.changedRowCount > this.maxRowsPerRequest) {
            this.errorMessage = this.tooManyRows();
            return;
        }
        if (!this.hasStorageMismatch) {
            this.sendChanges();
            return;
        }
        const dialogRef = this.dialog.open(ConfirmDialogComponent, {
            width: '500px',
            data: {
                title: this.translateService.instant('Change the data anyway?'),
                subtitle: this.storageMismatchText,
                cancelTitle: this.translateService.instant('Cancel'),
                confirmTitle: this.translateService.instant('Change data'),
            },
        });
        dialogRef.afterClosed().subscribe(result => {
            if (result === 'confirm') {
                this.sendChanges();
            }
        });
    }

    private sendChanges(): void {
        this.saving = true;
        this.errorMessage = '';
        this.datalakeRestService
            .updateDatasetRows(
                this.dataset.elementId,
                this.edits.updates(this.rows),
                this.hasStorageMismatch,
            )
            .pipe(finalize(() => (this.saving = false)))
            .subscribe({
                next: () => this.edits.applySavedChanges(this.rows),
                error: error => (this.errorMessage = this.describe(error)),
            });
    }

    get hasStorageMismatch(): boolean {
        return this.storageMismatches.length > 0;
    }

    /** Says why a change can reach further than the events it names. */
    get storageMismatchText(): string {
        return this.translateService.instant(
            'These properties are stored differently than the schema says: {{properties}}. A change can also affect events that are not shown here.',
            { properties: this.storageMismatches.join(', ') },
        );
    }

    deleteSelectedRows(): void {
        const selected = this.edits.selectedRows(this.rows);
        if (!selected.length || this.saving) {
            return;
        }
        if (selected.length > this.maxRowsPerRequest) {
            this.errorMessage = this.tooManyRows();
            return;
        }
        const dialogRef = this.dialog.open(ConfirmDialogComponent, {
            width: '500px',
            data: {
                title: this.translateService.instant(
                    'Delete {{count}} selected rows?',
                    { count: selected.length },
                ),
                subtitle: this.hasStorageMismatch
                    ? this.storageMismatchText
                    : this.translateService.instant(
                          'This operation cannot be undone.',
                      ),
                cancelTitle: this.translateService.instant('Cancel'),
                confirmTitle: this.translateService.instant('Delete rows'),
            },
        });
        dialogRef.afterClosed().subscribe(result => {
            if (result !== 'confirm') {
                return;
            }
            this.saving = true;
            this.errorMessage = '';
            this.datalakeRestService
                .deleteDatasetRows(
                    this.dataset.elementId,
                    selected.map(row => row.key),
                    this.hasStorageMismatch,
                )
                .pipe(finalize(() => (this.saving = false)))
                .subscribe({
                    next: () => {
                        const deleted = new Set(selected.map(row => row.id));
                        this.rows = this.rows.filter(
                            row => !deleted.has(row.id),
                        );
                        this.edits.forgetRows(selected);
                        this.edits.selectedRowIds.clear();
                    },
                    error: error => (this.errorMessage = this.describe(error)),
                });
        });
    }

    private tooManyRows(): string {
        return this.translateService.instant(
            'At most {{count}} rows can be changed at once.',
            { count: this.maxRowsPerRequest },
        );
    }

    // ---- search and replace -----------------------------------------------

    get replaceableColumns(): DataColumn[] {
        return this.columns.filter(column => column.replaceable);
    }

    openReplaceDialog(): void {
        if (!this.confirmDiscard()) {
            return;
        }
        const dialogRef = this.dialogService.open(
            DatasetReplaceDialogComponent,
            {
                panelType: PanelType.STANDARD_PANEL,
                disableClose: true,
                title: this.translateService.instant('Search and replace'),
                width: '60vw',
                data: {
                    datasetId: this.dataset.elementId,
                    columns: this.replaceableColumns,
                    storageMismatches: this.storageMismatches,
                    startDate: this.timeRangeActive
                        ? this.timeSettings.startTime
                        : undefined,
                    endDate: this.timeRangeActive
                        ? this.timeSettings.endTime
                        : undefined,
                },
            },
        );
        dialogRef.afterClosed().subscribe(changed => {
            if (changed) {
                this.loadLatestEvents();
            }
        });
    }

    // ---- shared ------------------------------------------------------------

    /** Reloading drops unsaved changes; ask before doing so. */
    private confirmDiscard(): boolean {
        if (!this.edits.hasUnsavedChanges()) {
            return true;
        }
        this.errorMessage = this.translateService.instant(
            'Save or discard your changes first.',
        );
        return false;
    }

    private resetEditState(): void {
        this.edits.reset();
        this.errorMessage = '';
    }

    private describe(error: any): string {
        return (
            error?.error?.notifications?.[0]?.title ??
            error?.error?.message ??
            this.translateService.instant('The change could not be applied.')
        );
    }

    navigateToCreateChart(): void {
        this.router.navigate(['chart', 'create'], {
            queryParams: {
                editMode: true,
                datasetId: this.dataset.elementId,
            },
        });
    }
}
