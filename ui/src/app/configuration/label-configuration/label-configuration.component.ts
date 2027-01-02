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
    Component,
    computed,
    OnInit,
    ViewChild,
    inject,
    signal,
    ChangeDetectionStrategy,
} from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { SpConfigurationTabsService } from '../configuration-tabs.service';
import { LabelsService, SpLabel } from '@streampipes/platform-services';
import { SpConfigurationRoutes } from '../configuration.breadcrumb';
import {
    ConfirmDialogComponent,
    DialogService,
    PanelType,
    SpAssetBrowserService,
    SpBreadcrumbService,
    SpLabelComponent,
    SplitSectionComponent,
    SpTableComponent,
} from '@streampipes/shared-ui';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import { MatSort, MatSortHeader } from '@angular/material/sort';
import { MatButton, MatIconButton } from '@angular/material/button';
import { SpEditLabelComponent } from './edit-label/edit-label.component';
import { MatTooltip } from '@angular/material/tooltip';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { NgTemplateOutlet } from '@angular/common';
import {
    catchError,
    EMPTY,
    filter,
    finalize,
    forkJoin,
    map,
    merge,
    of,
    switchMap,
    tap,
} from 'rxjs';
import { MatDialog } from '@angular/material/dialog';

@Component({
    selector: 'sp-label-configuration',
    templateUrl: './label-configuration.component.html',
    styleUrls: ['./label-configuration.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SplitSectionComponent,
        MatButton,
        NgTemplateOutlet,
        SpTableComponent,
        MatSort,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatSortHeader,
        MatCellDef,
        MatCell,
        SpLabelComponent,
        MatIconButton,
        MatTooltip,
        MatIcon,
        TranslatePipe,
    ],
})
export class SpLabelConfigurationComponent implements OnInit {
    private breadcrumbService = inject(SpBreadcrumbService);
    private labelsService = inject(LabelsService);
    private tabService = inject(SpConfigurationTabsService);
    private confirmDialog = inject(MatDialog);
    private dialog = inject(DialogService);
    private translateService = inject(TranslateService);

    private assetBrowser = inject(SpAssetBrowserService);
    readonly dataSource = new MatTableDataSource<SpLabel>();
    // Keep an open editor's uniqueness check in sync with catalog updates.
    readonly labels = signal<SpLabel[]>([]);
    readonly inUse = signal<Set<string> | null>(null);
    private readonly loading = signal(true);
    private readonly deleting = signal(false);
    readonly busy = computed(() => this.loading() || this.deleting());
    readonly error = signal<'load' | 'delete' | 'assigned' | 'usage' | null>(
        null,
    );

    constructor() {
        // The shared browser also reloads after changes from other tabs.
        merge(
            this.assetBrowser.assetData$.pipe(filter(Boolean)),
            toObservable(this.assetBrowser.loadFailed).pipe(
                filter(Boolean),
                map(() => null),
            ),
        )
            .pipe(
                switchMap(data =>
                    data
                        ? of({
                              labels: data.labels,
                              usage: this.labelsService.extractLabelIds(
                                  data.assets,
                              ),
                          })
                        : this.loadWithoutBrowser(),
                ),
                takeUntilDestroyed(),
            )
            .subscribe(result => {
                this.loading.set(false);
                if (!result) {
                    this.inUse.set(null);
                    this.error.set('load');
                    return;
                }
                this.labels.set(result.labels);
                this.dataSource.data = result.labels;
                this.inUse.set(result.usage ? new Set(result.usage) : null);
                this.error.set(result.usage ? null : 'usage');
            });
    }

    @ViewChild(MatSort)
    set sort(sort: MatSort) {
        this.dataSource.sort = sort;
    }

    ngOnInit(): void {
        this.breadcrumbService.updateBreadcrumb([
            SpConfigurationRoutes.BASE,
            { label: this.tabService.getTabTitle('labels') },
        ]);
    }

    reloadLabels(): void {
        this.loading.set(true);
        this.assetBrowser.loadAssetData();
    }

    // Labels can still be managed if the browser cannot load sites or asset links.
    private loadWithoutBrowser() {
        return forkJoin({
            labels: this.labelsService.getAllLabels(),
            usage: this.labelsService
                .getLabelsInUse()
                .pipe(catchError(() => of(null))),
        }).pipe(catchError(() => of(null)));
    }

    editLabel(label?: SpLabel): void {
        this.dialog
            .open(SpEditLabelComponent, {
                panelType: PanelType.STANDARD_PANEL,
                title: label
                    ? this.translateService.instant('Edit label')
                    : this.translateService.instant('New label'),
                width: '30rem',
                data: { label, labels: this.labels.asReadonly() },
            })
            .afterClosed()
            .subscribe(saved => {
                if (saved) this.refreshLabels();
            });
    }

    deleteLabel(label: SpLabel): void {
        if (this.busy() || this.inUse()?.has(label._id) !== false) return;
        this.confirmDialog
            .open(ConfirmDialogComponent, {
                width: '30rem',
                data: {
                    title: this.translateService.instant(
                        'Delete label “{{name}}”?',
                        { name: label.label },
                    ),
                    subtitle: this.translateService.instant(
                        'This action cannot be reversed!',
                    ),
                    cancelTitle: this.translateService.instant('Cancel'),
                    confirmTitle: this.translateService.instant('Delete label'),
                },
            })
            .afterClosed()
            .pipe(
                filter(result => result === 'confirm'),
                tap(() => this.deleting.set(true)),
                // A label may have been assigned elsewhere while the dialog was open.
                switchMap(() => this.labelsService.getLabelsInUse()),
                switchMap(ids => {
                    this.inUse.set(new Set(ids));
                    if (ids.includes(label._id)) {
                        this.error.set('assigned');
                        return EMPTY;
                    }
                    return this.labelsService.deleteLabel(
                        label._id,
                        label._rev,
                    );
                }),
                finalize(() => this.deleting.set(false)),
            )
            .subscribe({
                next: () => this.refreshLabels(),
                error: () => this.error.set('delete'),
            });
    }

    private refreshLabels(): void {
        this.loading.set(true);
        this.assetBrowser.refreshBrowserAssetData();
    }
}
