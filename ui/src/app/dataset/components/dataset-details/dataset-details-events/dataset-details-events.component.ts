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
    OnInit,
    ViewChild,
    inject,
} from '@angular/core';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatPrefix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatDivider } from '@angular/material/divider';
import { MatMenu, MatMenuTrigger } from '@angular/material/menu';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    DatalakeQueryParameters,
    DatasetRowUpdate,
    FilterExpressionGroup,
    SpQueryResult,
    QuickTimeSelection,
    TimeSettings,
} from '@streampipes/platform-services';
import {
    ConfirmDialogComponent,
    CurrentUserService,
    DialogService,
    FormFieldComponent,
    PanelType,
    SpAlertBannerComponent,
    SpLabelComponent,
    SpRangeSelectionDirective,
    SpSecondaryToolbarComponent,
    SpSpinnerComponent,
    TimeRangeSelectorComponent,
    TimeSelectionService,
} from '@streampipes/shared-ui';
import { catchError, finalize, of } from 'rxjs';
import { UserRole } from '../../../../core/auth/user-role.enum';
import { SpConfigurationRoutes } from '../../../../configuration/configuration.breadcrumb';
import { UserPrivilege } from '../../../../core/auth/user-privilege.enum';
import { DatasetReplaceDialogComponent } from '../../../dialog/replace-values/dataset-replace-dialog.component';
import { SpAbstractDatasetDetailsDirective } from '../abstract-dataset-details.directive';
import { SpDatasetDetailsLayoutComponent } from '../dataset-details-layout/dataset-details-layout.component';
import {
    DataCellValue,
    DataColumn,
    DataFilter,
    DataFilterOperator,
    DataRow,
    TIME_COLUMN,
    buildDataColumns,
    filterOperators,
    formatTimestamp,
    isFilterComplete,
    mergeOlderRows,
    parseCellInput,
    toDataRows,
    toFilterCondition,
} from './dataset-data.model';

/**
 * Upper bound when no end is chosen (year 2100). The current time is not
 * enough, because events can carry timestamps ahead of the browser clock.
 */
const FAR_FUTURE = 4102444800000;
const ALL_DATA = 'all-data';

interface EditedCell {
    rowId: string;
    column: string;
    text: string;
    invalid: boolean;
}

@Component({
    selector: 'sp-dataset-details-events',
    templateUrl: './dataset-details-events.component.html',
    styleUrls: ['./dataset-details-events.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpDatasetDetailsLayoutComponent,
        SpAlertBannerComponent,
        SpSpinnerComponent,
        SpSecondaryToolbarComponent,
        SpRangeSelectionDirective,
        MatButton,
        MatIcon,
        MatFormField,
        MatPrefix,
        MatInput,
        MatSelect,
        MatOption,
        MatCheckbox,
        MatTooltip,
        MatMenu,
        MatMenuTrigger,
        MatDivider,
        FormFieldComponent,
        SpLabelComponent,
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
    private host = inject<ElementRef<HTMLElement>>(ElementRef);
    private dialog = inject(MatDialog);
    private dialogService = inject(DialogService);
    private translateService = inject(TranslateService);
    private timeSelectionService = inject(TimeSelectionService);
    private currentUserService = inject(CurrentUserService);

    eventLimit = 100;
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
    filter: DataFilter = { column: '', operator: '=', value: '' };
    /** The filters the table was loaded with; the fields above are the draft in the panel. */
    private appliedFilters = {
        filter: { column: '', operator: '=', value: '' } as DataFilter,
    };
    private appliedTimeSettings: TimeSettings = this.allData();
    activeFilterLabels: string[] = [];

    @ViewChild('filterMenuTrigger')
    filterMenuTrigger?: MatMenuTrigger;

    /** The user may write this dataset type and the storage can edit rows. */
    canEdit = false;
    private maxRowsPerRequest = 1000;

    selectedRowIds = new Set<string>();
    /** Changed values by row id and column, not yet saved. */
    pendingChanges = new Map<string, Record<string, DataCellValue>>();
    editedCell: EditedCell | null = null;
    saving = false;
    errorMessage = '';

    ngOnInit(): void {
        super.onInit();
    }

    onDatasetLoaded(): void {
        this.breadcrumbService.updateBreadcrumb([
            SpConfigurationRoutes.BASE,
            { label: 'Datasets', link: ['datasets'] },
            { label: this.dataset.measureName },
            { label: 'Data' },
        ]);
        this.columns = buildDataColumns(this.dataset);
        this.loadEditCapabilities();
        this.loadLatestEvents();
    }

    // ---- loading ---------------------------------------------------------

    loadLatestEvents(): void {
        if (!this.dataset) {
            return;
        }
        this.loadingEvents = true;
        this.loadFailed = false;
        this.resetEditState();
        this.query(this.upperTimeBound())
            .pipe(finalize(() => (this.loadingEvents = false)))
            .subscribe(result => {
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
        this.loadingOlder = true;
        this.query(oldest + 1)
            .pipe(finalize(() => (this.loadingOlder = false)))
            .subscribe(result => {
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
        this.loadingOlder = true;
        this.query(timestamp)
            .pipe(finalize(() => (this.loadingOlder = false)))
            .subscribe(result => {
                const older = toDataRows(result, this.columns);
                this.hasOlderRows = older.length >= this.eventLimit;
                this.rows = mergeOlderRows(this.rows, older);
            });
    }

    /** @param endExclusive only events before this timestamp are returned */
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
        const filterColumn = this.filterColumn;
        if (isFilterComplete(this.filter, filterColumn)) {
            const expression: FilterExpressionGroup = {
                type: 'group',
                operator: 'AND',
                children: [toFilterCondition(this.filter, filterColumn)],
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
        this.eventLimit = Math.min(Math.max(Number(value) || 1, 1), 1000);
        this.loadLatestEvents();
    }

    refreshLatestEvents(): void {
        this.onEventLimitChange(this.eventLimit);
    }

    applyFilters(): void {
        if (!this.confirmDiscard()) {
            return;
        }
        if (!isFilterComplete(this.filter, this.filterColumn)) {
            this.filter = { column: '', operator: '=', value: '' };
        }
        this.commitFilters();
    }

    resetFilters(): void {
        if (!this.confirmDiscard()) {
            return;
        }
        this.filter = { column: '', operator: '=', value: '' };
        this.commitFilters();
    }

    /** Drops edits in the filter panel that were not applied. */
    restoreFilterDraft(): void {
        this.filter = { ...this.appliedFilters.filter };
    }

    private commitFilters(): void {
        this.appliedFilters = {
            filter: { ...this.filter },
        };
        this.activeFilterLabels = this.describeFilters();
        this.filterMenuTrigger?.closeMenu();
        this.loadLatestEvents();
    }

    private describeFilters(): string[] {
        const labels: string[] = [];
        if (this.filter.column) {
            const operator =
                this.filter.operator === 'contains'
                    ? this.translateService.instant('contains')
                    : this.filter.operator;
            labels.push(
                `${this.filter.column} ${operator} ${this.filter.value}`,
            );
        }
        return labels;
    }

    onFilterColumnChange(): void {
        const column = this.filterColumn;
        if (column && !filterOperators(column).includes(this.filter.operator)) {
            this.filter.operator = '=';
        }
    }

    get filterColumn(): DataColumn | undefined {
        return this.columns.find(column => column.name === this.filter.column);
    }

    get filterableColumns(): DataColumn[] {
        return this.columns.filter(
            column =>
                column.kind === 'dimension' ||
                (column.kind === 'measurement' && column.editable),
        );
    }

    get availableFilterOperators(): DataFilterOperator[] {
        return this.filterColumn ? filterOperators(this.filterColumn) : ['='];
    }

    // ---- editing single values ---------------------------------------------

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
                this.maxRowsPerRequest =
                    capabilities?.maxRowsPerRequest ?? this.maxRowsPerRequest;
            });
    }

    isEditable(column: DataColumn): boolean {
        return this.canEdit && column.editable && !this.saving;
    }

    isEditing(row: DataRow, column: DataColumn): boolean {
        return (
            this.editedCell?.rowId === row.id &&
            this.editedCell?.column === column.name
        );
    }

    startEditing(row: DataRow, column: DataColumn): void {
        if (!this.isEditable(column)) {
            return;
        }
        this.commitEditing();
        if (this.editedCell) {
            // The previous cell still holds an invalid value.
            return;
        }
        const value = this.cellValue(row, column);
        this.editedCell = {
            rowId: row.id,
            column: column.name,
            text: value === null ? '' : String(value),
            invalid: false,
        };
        // The input only exists after the next render.
        setTimeout(() =>
            this.host.nativeElement
                .querySelector<HTMLElement>('.cell-input')
                ?.focus(),
        );
    }

    /** Keeps the cell open when its text is not a value of the column type. */
    commitEditing(): void {
        const cell = this.editedCell;
        if (!cell) {
            return;
        }
        const row = this.rows.find(candidate => candidate.id === cell.rowId);
        const column = this.columns.find(
            candidate => candidate.name === cell.column,
        );
        if (!row || !column) {
            this.editedCell = null;
            return;
        }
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

    cellValue(row: DataRow, column: DataColumn): DataCellValue {
        const changes = this.pendingChanges.get(row.id);
        return changes && column.name in changes
            ? changes[column.name]
            : row.values[column.name];
    }

    get pendingChangeCount(): number {
        let count = 0;
        this.pendingChanges.forEach(
            changes => (count += Object.keys(changes).length),
        );
        return count;
    }

    discardChanges(): void {
        this.pendingChanges.clear();
        this.editedCell = null;
        this.errorMessage = '';
    }

    saveChanges(): void {
        this.commitEditing();
        if (this.editedCell || !this.pendingChanges.size || this.saving) {
            return;
        }
        if (this.pendingChanges.size > this.maxRowsPerRequest) {
            this.errorMessage = this.translateService.instant(
                'At most {{count}} rows can be changed at once.',
                { count: this.maxRowsPerRequest },
            );
            return;
        }
        const updates: DatasetRowUpdate[] = [];
        this.pendingChanges.forEach((changes, id) => {
            const row = this.rows.find(candidate => candidate.id === id);
            if (row) {
                updates.push({
                    key: row.key,
                    values: changes as DatasetRowUpdate['values'],
                });
            }
        });
        this.saving = true;
        this.errorMessage = '';
        this.datalakeRestService
            .updateDatasetRows(this.dataset.elementId, updates)
            .pipe(finalize(() => (this.saving = false)))
            .subscribe({
                next: () => {
                    this.pendingChanges.forEach((changes, id) => {
                        const row = this.rows.find(
                            candidate => candidate.id === id,
                        );
                        if (row) {
                            Object.assign(row.values, changes);
                        }
                    });
                    this.pendingChanges.clear();
                },
                error: error => (this.errorMessage = this.describe(error)),
            });
    }

    // ---- deleting rows -------------------------------------------------------

    toggleRow(row: DataRow, selected: boolean): void {
        if (selected) {
            this.selectedRowIds.add(row.id);
        } else {
            this.selectedRowIds.delete(row.id);
        }
    }

    toggleAllRows(selected: boolean): void {
        this.selectedRowIds = new Set(
            selected ? this.rows.map(row => row.id) : [],
        );
    }

    get allRowsSelected(): boolean {
        return (
            this.rows.length > 0 &&
            this.selectedRowIds.size === this.rows.length
        );
    }

    deleteSelectedRows(): void {
        const selected = this.rows.filter(row =>
            this.selectedRowIds.has(row.id),
        );
        if (!selected.length || this.saving) {
            return;
        }
        if (selected.length > this.maxRowsPerRequest) {
            this.errorMessage = this.translateService.instant(
                'At most {{count}} rows can be changed at once.',
                { count: this.maxRowsPerRequest },
            );
            return;
        }
        const dialogRef = this.dialog.open(ConfirmDialogComponent, {
            width: '500px',
            data: {
                title: this.translateService.instant(
                    'Delete {{count}} selected rows?',
                    { count: selected.length },
                ),
                subtitle: this.translateService.instant(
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
                )
                .pipe(finalize(() => (this.saving = false)))
                .subscribe({
                    next: () => {
                        const deleted = new Set(selected.map(row => row.id));
                        this.rows = this.rows.filter(
                            row => !deleted.has(row.id),
                        );
                        deleted.forEach(id => this.pendingChanges.delete(id));
                        this.selectedRowIds.clear();
                    },
                    error: error => (this.errorMessage = this.describe(error)),
                });
        });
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
        this.commitEditing();
        if (!this.pendingChanges.size && !this.editedCell) {
            return true;
        }
        this.errorMessage = this.translateService.instant(
            'Save or discard your changes first.',
        );
        return false;
    }

    private resetEditState(): void {
        this.pendingChanges.clear();
        this.selectedRowIds.clear();
        this.editedCell = null;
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
