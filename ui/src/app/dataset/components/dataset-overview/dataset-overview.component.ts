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

import { DatePipe } from '@angular/common';
import { CdkCopyToClipboard } from '@angular/cdk/clipboard';
import {
    AfterViewInit,
    Component,
    inject,
    OnDestroy,
    OnInit,
    ViewChild,
    ChangeDetectionStrategy,
} from '@angular/core';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import { DatasetOverviewEntry } from './dataset-overview-entry';
import {
    DatasetDetailsUpdate,
    DatasetMetadata,
    DatalakeRestService,
    DatasetSummaryDto,
} from '@streampipes/platform-services';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort, MatSortHeader } from '@angular/material/sort';
import {
    CurrentUserService,
    DataDownloadDialogComponent,
    DialogRef,
    DialogService,
    LocalStorageService,
    OBJECT_MANAGE_RESOURCE_UNCHANGED,
    ObjectManageDialogComponent,
    ObjectManageDialogResourceConfig,
    PanelType,
    SpAssetBrowserService,
    SpBasicViewComponent,
    SpBreadcrumbService,
    SpPageHeaderComponent,
    SpSpinnerComponent,
    SpTableActionsDirective,
    SpTableAssetContextConfig,
    SpTableCardDirective,
    SpTableComponent,
    SpTableMultiActionExecuteEvent,
    SpTableMultiActionOption,
} from '@streampipes/shared-ui';
import { DeleteDatasetDialogComponent } from '../../dialog/delete-dataset/delete-dataset-dialog.component';
import { DatasetReference } from '../../model/dataset-reference.model';
import { SpConfigurationRoutes } from '../../../configuration/configuration.breadcrumb';
import { DataRetentionDialogComponent } from '../../dialog/data-retention-dialog/data-retention-dialog.component';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { DataRetentionLogDialogComponent } from '../../dialog/data-retention-log-dialog/data-retention-log-dialog.component';
import { UserPrivilege } from '../../../core/auth/user-privilege.enum';
import { UserRole } from '../../../core/auth/user-role.enum';
import { CsvImportDialogComponent } from '../../dialog/csv-import-dialog/csv-import-dialog.component';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatTooltip } from '@angular/material/tooltip';
import { MatIcon } from '@angular/material/icon';
import { AsyncPipe, NgStyle, NgTemplateOutlet } from '@angular/common';
import { MatMenuItem } from '@angular/material/menu';
import { catchError, of, Subscription, tap } from 'rxjs';
import { DatasetLastEventLabelComponent } from './dataset-last-event-label/dataset-last-event-label.component';
import { DatasetOverviewCardComponent } from './dataset-overview-card/dataset-overview-card.component';

/**
 * Returns the name and description that differ from the loaded dataset,
 * undefined if neither was changed.
 */
export function changedDatasetDetails(
    loaded: DatasetMetadata,
    edited: DatasetMetadata,
): DatasetDetailsUpdate | undefined {
    const details: DatasetDetailsUpdate = {};
    if (edited.measureName !== loaded.measureName) {
        details.name = edited.measureName;
    }
    if ((edited.description ?? '') !== (loaded.description ?? '')) {
        details.description = edited.description ?? '';
    }
    return Object.keys(details).length > 0 ? details : undefined;
}

/**
 * The backend answers a rejected dataset update with the plain message as body.
 */
export function toSaveErrorMessage(error: unknown): string | undefined {
    if (
        error instanceof HttpErrorResponse &&
        typeof error.error === 'string' &&
        error.error.trim()
    ) {
        return error.error;
    }
    return undefined;
}

@Component({
    selector: 'sp-dataset-overview',
    templateUrl: './dataset-overview.component.html',
    styleUrls: ['./dataset-overview.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        DatePipe,
        CdkCopyToClipboard,
        MatIconButton,
        MatTooltip,
        MatIcon,
        MatSort,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatSortHeader,
        MatCellDef,
        MatCell,
        SpSpinnerComponent,
        NgStyle,
        MatMenuItem,
        MatButton,
        TranslatePipe,
        SpTableComponent,
        SpBasicViewComponent,
        SpPageHeaderComponent,
        SpTableActionsDirective,
        SpTableCardDirective,
        DatasetLastEventLabelComponent,
        DatasetOverviewCardComponent,
        AsyncPipe,
        NgTemplateOutlet,
    ],
})
export class DatasetOverviewComponent
    implements OnInit, AfterViewInit, OnDestroy
{
    paginator: MatPaginator;
    @ViewChild(MatSort) sort: MatSort;
    @ViewChild(SpTableComponent)
    spTable!: SpTableComponent<DatasetOverviewEntry>;

    private datasetRestService = inject(DatalakeRestService);
    private dialogService = inject(DialogService);
    private breadcrumbService = inject(SpBreadcrumbService);
    private translateService = inject(TranslateService);
    private currentUserService = inject(CurrentUserService);
    private assetFilterService = inject(SpAssetBrowserService);
    private router = inject(Router);

    readonly pageHeaderAssetLinkType$ =
        this.assetFilterService.getAssetLinkType$('dataset');
    dataSource: MatTableDataSource<DatasetOverviewEntry> =
        new MatTableDataSource([]);
    availableDatasets: DatasetOverviewEntry[] = [];
    filteredDatasets: DatasetOverviewEntry[] = [];
    readonly assetContextConfig: SpTableAssetContextConfig = {
        resourceLinkType: 'dataset',
        resourceIdKey: 'elementId',
    };

    readonly downloadDatasetActionOption: SpTableMultiActionOption = {
        value: 'download',
        label: this.translateService.instant('Download selected'),
        icon: 'download',
    };

    readonly bulkDatasetActionOptions: SpTableMultiActionOption[] = [
        this.downloadDatasetActionOption,
        {
            value: 'truncate',
            label: this.translateService.instant('Truncate selected'),
            icon: 'local_fire_department',
        },
        {
            value: 'delete',
            label: this.translateService.instant('Delete selected'),
            icon: 'delete',
        },
    ];

    readonly readOnlyDatasetActionOptions: SpTableMultiActionOption[] = [
        this.downloadDatasetActionOption,
    ];

    executeSelectedDatasetAction(
        event: SpTableMultiActionExecuteEvent<DatasetOverviewEntry>,
    ): void {
        if (event.action === 'download' && event.selectedRows.length) {
            this.openMultiDownloadDialog(event.selectedRows);
            return;
        }
        if (
            !this.writeAccess ||
            !event.selectedRows.length ||
            (event.action !== 'delete' && event.action !== 'truncate')
        ) {
            return;
        }
        const deleteDialog = event.action === 'delete';
        const datasets = event.selectedRows.filter(
            dataset => !deleteDialog || dataset.remove,
        );
        const dialogRef = this.dialogService.open(
            DeleteDatasetDialogComponent,
            {
                panelType: PanelType.STANDARD_PANEL,
                disableClose: true,
                title: this.translateService.instant(
                    deleteDialog ? 'Delete data' : 'Truncate data',
                ),
                width: '70vw',
                data: {
                    datasets: datasets.map(dataset =>
                        this.toDatasetReference(dataset),
                    ),
                    skippedDatasetNames: event.selectedRows
                        .filter(dataset => deleteDialog && !dataset.remove)
                        .map(dataset => dataset.name),
                    deleteDialog,
                },
            },
        );
        dialogRef.afterClosed().subscribe(refresh => {
            if (refresh || dialogRef.componentInstance?.instance?.hasChanges) {
                this.spTable.clearSelection();
                this.loadAvailableDatasets();
            }
        });
    }

    displayedColumns: string[] = [
        'name',
        'assetContext',
        'pipeline',
        'lastEvent',
        'retention',
        'actions',
    ];

    private localStorageService = inject(LocalStorageService);

    pageSize = this.localStorageService.get('paginator-page-size', 10);
    pageIndex = 0;
    isAdmin = false;
    writeAccess = false;
    assetFilter$: Subscription;
    private tableSubscriptions = new Subscription();
    currentTime = Date.now();
    currentFilterIds: Set<string> = new Set<string>();

    constructor() {
        this.dataSource.sortingDataAccessor = (configurationEntry, column) => {
            if (column === 'pipeline') {
                return configurationEntry.pipelines.join(', ');
            } else if (column === 'lastEvent') {
                return configurationEntry.lastEvent ?? 0;
            }

            return configurationEntry[column];
        };
    }

    ngOnInit(): void {
        this.assetFilterService.applyAssetLinkType('dataset');
        this.assetFilter$ =
            this.assetFilterService.currentAssetFilter$.subscribe(filter => {
                this.currentFilterIds = filter?.activeElementIds;
                this.applyDatasetFilters(this.currentFilterIds);
            });
        this.breadcrumbService.updateBreadcrumb([
            SpConfigurationRoutes.BASE,
            { label: 'Datasets' },
        ]);
        this.loadAvailableDatasets();
        const currentUser = this.currentUserService.getCurrentUser();
        this.isAdmin = currentUser.roles.indexOf(UserRole.ROLE_ADMIN) > -1;
        this.writeAccess =
            currentUser.roles.indexOf(UserPrivilege.PRIVILEGE_WRITE_DATASET) >
                -1 || this.isAdmin;
    }

    ngAfterViewInit() {
        this.paginator = this.spTable.paginator;
        this.dataSource.sort = this.sort;

        this.tableSubscriptions.add(
            this.spTable.paginator.page.subscribe(event => {
                this.pageIndex = event.pageIndex;
                this.pageSize = event.pageSize;
            }),
        );
        this.tableSubscriptions.add(
            this.dataSource.connect().subscribe(datasets => {
                this.receiveLastEventTimes(datasets);
            }),
        );
    }

    ngOnDestroy(): void {
        this.assetFilter$?.unsubscribe();
        this.tableSubscriptions.unsubscribe();
    }

    loadAvailableDatasets(): void {
        this.availableDatasets = [];
        this.datasetRestService
            .getMeasurementSummary()
            .subscribe(datasetSummary => {
                this.availableDatasets = datasetSummary.resources.map(dataset =>
                    this.toOverviewEntry(dataset),
                );

                this.availableDatasets.sort((a, b) =>
                    a.name.localeCompare(b.name),
                );
                this.applyDatasetFilters(this.currentFilterIds);
            });
    }

    applyDatasetFilters(elementIds: Set<string>): void {
        this.currentFilterIds = elementIds;
        if (elementIds === undefined) {
            this.filteredDatasets = [];
        } else if (elementIds.size === 0) {
            this.filteredDatasets = this.availableDatasets;
        } else {
            this.filteredDatasets = this.availableDatasets.filter(dataset =>
                elementIds.has(dataset.elementId),
            );
        }

        this.dataSource.data = this.filteredDatasets;
        this.updatePaginatorAfterFiltering();

        setTimeout(() => {
            this.dataSource.paginator = this.paginator;
            this.dataSource.sort = this.sort;
        });
    }

    updatePaginatorAfterFiltering(): void {
        if (!this.paginator) {
            return;
        }

        const maxPageIndex = Math.max(
            Math.ceil(this.filteredDatasets.length / this.pageSize) - 1,
            0,
        );
        if (this.pageIndex > maxPageIndex) {
            this.pageIndex = maxPageIndex;
            this.paginator.pageIndex = maxPageIndex;
        }
    }

    truncateDataset(dataset: DatasetOverviewEntry): void {
        const dialogRef: DialogRef<DeleteDatasetDialogComponent> =
            this.dialogService.open(DeleteDatasetDialogComponent, {
                panelType: PanelType.STANDARD_PANEL,
                title: this.translateService.instant('Truncate data'),
                width: '70vw',
                data: {
                    dataset: this.toDatasetReference(dataset),
                    deleteDialog: false,
                },
            });

        dialogRef.afterClosed().subscribe(data => {
            if (data) {
                this.loadAvailableDatasets();
            }
        });
    }

    deleteDataset(dataset: DatasetOverviewEntry): void {
        const dialogRef: DialogRef<DeleteDatasetDialogComponent> =
            this.dialogService.open(DeleteDatasetDialogComponent, {
                panelType: PanelType.STANDARD_PANEL,
                title: this.translateService.instant('Delete data'),
                width: '70vw',
                data: {
                    dataset: this.toDatasetReference(dataset),
                    deleteDialog: true,
                },
            });

        dialogRef.afterClosed().subscribe(data => {
            if (data) {
                this.loadAvailableDatasets();
            }
        });
    }

    openDownloadDialog(dataset: DatasetOverviewEntry): void {
        this.openMultiDownloadDialog([dataset]);
    }

    openMultiDownloadDialog(datasets: DatasetOverviewEntry[]): void {
        this.dialogService.open(DataDownloadDialogComponent, {
            panelType: PanelType.SLIDE_IN_PANEL,
            title: this.translateService.instant('Download data'),
            width: '50vw',
            data: {
                dataDownloadDialogModel: {
                    // requests use the element ID; the name is shown and used for the file name
                    datasets: datasets.map(dataset => ({
                        identifier: dataset.elementId,
                        name: dataset.name,
                    })),
                },
            },
        });
    }

    private toDatasetReference(
        dataset: DatasetOverviewEntry,
    ): DatasetReference {
        return { elementId: dataset.elementId, name: dataset.name };
    }

    openDatasetDetails(elementId: string): void {
        this.router.navigate(['datasets', elementId]);
    }

    openRetentionDialog(datasetName: string): void {
        const dialogRef: DialogRef<DataRetentionDialogComponent> =
            this.dialogService.open(DataRetentionDialogComponent, {
                panelType: PanelType.SLIDE_IN_PANEL,
                title: this.translateService.instant('Set Data Retention'),
                width: '50vw',
                data: {
                    dataRetentionDialogModel: {
                        measureName: datasetName,
                    },
                    measurementIndex: datasetName,
                },
            });

        dialogRef.afterClosed().subscribe(data => {
            if (data) {
                setTimeout(() => {
                    this.loadAvailableDatasets();
                }, 1000);
            }
        });
    }

    openRetentionLog(datasetId: string): void {
        this.datasetRestService.getMeasurement(datasetId).subscribe({
            next: dataset => {
                this.openRetentionLogDialog(dataset);
            },
        });
    }

    onPageChange(event: any): void {
        this.pageIndex = event.pageIndex;
        this.pageSize = event.pageSize;
    }

    receiveLastEventTimes(datasets: DatasetOverviewEntry[]): void {
        const unloadedDatasets = datasets.filter(
            dataset => dataset.lastEvent === null && !dataset.lastEventLoading,
        );
        if (unloadedDatasets.length > 0) {
            this.queryLastEventTimes(unloadedDatasets);
        }
    }
    showManageDialog(element: DatasetOverviewEntry): void {
        this.datasetRestService.getMeasurement(element.elementId).subscribe({
            next: dataset => {
                // name and description as they are stored
                let saved = dataset;
                const resourceConfig: ObjectManageDialogResourceConfig<DatasetMetadata> =
                    {
                        resourceLabel: 'Dataset',
                        nameLabel: 'Dataset name',
                        descriptionLabel: 'Description',
                        nameProperty: 'measureName',
                        assetLinkType: 'dataset',
                        // Only the name and the description are sent, and only
                        // if they changed: the dialog works on a copy that may
                        // be older than the stored dataset. A changed name
                        // renames the dataset.
                        saveResource: resource => {
                            const details = changedDatasetDetails(
                                saved,
                                resource,
                            );
                            if (!details) {
                                return of(OBJECT_MANAGE_RESOURCE_UNCHANGED);
                            }
                            return this.datasetRestService
                                .updateMeasurementDetails(
                                    dataset.elementId,
                                    details,
                                )
                                .pipe(
                                    // The dialog may stay open after this
                                    // save, so later saves compare with what
                                    // is stored now.
                                    tap(() => {
                                        saved = {
                                            ...saved,
                                            measureName: resource.measureName,
                                            description: resource.description,
                                        } as DatasetMetadata;
                                    }),
                                );
                        },
                        saveErrorMessage: error => toSaveErrorMessage(error),
                    };

                const dialogRef = this.dialogService.open(
                    ObjectManageDialogComponent,
                    {
                        panelType: PanelType.SLIDE_IN_PANEL,
                        title: this.translateService.instant('Manage'),
                        width: '50vw',
                        data: {
                            objectInstanceId: element.elementId,
                            resource: { ...dataset },
                            saveMode: 'immediate',
                            resourceConfig,
                        },
                    },
                );
                dialogRef.afterClosed().subscribe(refresh => {
                    if (refresh) {
                        this.loadAvailableDatasets();
                    }
                });
            },
        });
    }

    openCsvImportDialog(): void {
        const dialogRef: DialogRef<CsvImportDialogComponent> =
            this.dialogService.open(CsvImportDialogComponent, {
                panelType: PanelType.SLIDE_IN_PANEL,
                title: this.translateService.instant('Import CSV'),
                width: '60vw',
                data: {
                    existingDatasets: this.availableDatasets.map(dataset =>
                        this.toDatasetReference(dataset),
                    ),
                },
            });

        dialogRef.afterClosed().subscribe(refresh => {
            const importCompleted =
                dialogRef.componentInstance?.instance?.hasImportResult?.() ===
                true;
            if (refresh || importCompleted) {
                this.loadAvailableDatasets();
            }
        });
    }

    queryLastEventTimes(datasets: DatasetOverviewEntry[]): void {
        this.applyLastEventLoadingStatus(datasets, true);
        this.datasetRestService
            .getLatestMeasurementEvents(
                datasets.map(dataset => dataset.elementId),
            )
            .pipe(catchError(() => of({} as Record<string, number>)))
            .subscribe(latestEvents => {
                this.applyLastEventLoadingStatus(datasets, false);
                datasets.forEach(dataset => {
                    dataset.lastEvent = latestEvents[dataset.elementId] ?? 0;
                });
            });
    }

    applyLastEventLoadingStatus(
        datasets: DatasetOverviewEntry[],
        status: boolean,
    ): void {
        datasets.forEach(dataset => {
            dataset.lastEventLoading = status;
        });
    }

    private toOverviewEntry(dataset: DatasetSummaryDto): DatasetOverviewEntry {
        const entry = new DatasetOverviewEntry();
        entry.elementId = dataset.elementId;
        entry.name = dataset.measureName;
        entry.description = dataset.description ?? '';
        entry.pipelines = dataset.pipelines;
        entry.retentionConfigured = dataset.retentionConfigured;
        entry.lastExport = dataset.lastExport;
        entry.lastRetentionStatus = dataset.lastRetentionStatus;
        entry.remove = dataset.removable;
        entry.lastEvent = null;
        return entry;
    }

    private openRetentionLogDialog(dataset: DatasetMetadata): void {
        const dialogRef: DialogRef<DataRetentionLogDialogComponent> =
            this.dialogService.open(DataRetentionLogDialogComponent, {
                panelType: PanelType.STANDARD_PANEL,
                title: this.translateService.instant('Retention Log'),
                width: '100vw',
                data: {
                    retentionLog:
                        dataset.retentionTime?.retentionExportConfig
                            ?.retentionLog ?? [],
                },
            });

        dialogRef.afterClosed().subscribe(data => {
            if (data) {
                setTimeout(() => {
                    this.loadAvailableDatasets();
                }, 1000);
            }
        });
    }
}
