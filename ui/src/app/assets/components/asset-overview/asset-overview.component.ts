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
    inject,
    OnDestroy,
    OnInit,
    ViewChild,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import {
    AssetSummaryDto,
    AssetSiteDesc,
    AssetManagementService,
    SpAssetModel,
} from '@streampipes/platform-services';
import {
    ConfirmDialogComponent,
    CurrentUserService,
    DialogService,
    ObjectManageDialogComponent,
    ObjectManageDialogResourceConfig,
    PanelType,
    SpAssetBrowserService,
    SpBasicViewComponent,
    SpBreadcrumbService,
    SpPageHeaderComponent,
    SpTableActionsDirective,
    SpTableColumnFilterComponent,
    SpTableColumnFilterConfig,
    SpTableComponent,
} from '@streampipes/shared-ui';
import { copyAssetHierarchy } from '../../utils/copy-asset-hierarchy';
import { moveAssetToParent } from '../../utils/move-asset';
import { SpAssetRoutes } from '../../assets.breadcrumb';
import { Router } from '@angular/router';
import { IdGeneratorService } from '../../../core-services/id-generator/id-generator.service';
import { UserPrivilege } from '../../../core/auth/user-privilege.enum';
import { MatDialog } from '@angular/material/dialog';
import { Subscription } from 'rxjs';
import { concatMap } from 'rxjs/operators';
import { _, TranslatePipe, TranslateService } from '@ngx-translate/core';
import { MatSort, MatSortHeader } from '@angular/material/sort';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatTooltip } from '@angular/material/tooltip';
import { MatMenuItem } from '@angular/material/menu';
import { MatIcon } from '@angular/material/icon';
import {
    MoveAssetDialogComponent,
    MoveAssetDialogResult,
} from '../../dialog/move-asset-dialog.component';

import { FavoriteToggleComponent } from '../../../favorites/favorite-toggle.component';
import { FavoritesStore } from '../../../favorites/favorites.store';

type ManageableAsset = SpAssetModel & {
    name: string;
    description: string;
};

@Component({
    selector: 'sp-asset-overview',
    templateUrl: './asset-overview.component.html',
    styleUrls: ['./asset-overview.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FavoriteToggleComponent,
        SpBasicViewComponent,
        MatButton,
        MatIconButton,
        MatTooltip,
        SpPageHeaderComponent,
        SpTableComponent,
        SpTableColumnFilterComponent,
        MatSort,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatSortHeader,
        MatCellDef,
        MatCell,
        SpTableActionsDirective,
        MatMenuItem,
        MatIcon,
        TranslatePipe,
    ],
})
export class SpAssetOverviewComponent implements OnInit, OnDestroy {
    private assetService = inject(AssetManagementService);
    private breadcrumbService = inject(SpBreadcrumbService);
    private dialogService = inject(DialogService);
    private router = inject(Router);
    private idGeneratorService = inject(IdGeneratorService);
    private assetBrowserService = inject(SpAssetBrowserService);
    private currentUserService = inject(CurrentUserService);
    private dialog = inject(MatDialog);
    private translateService = inject(TranslateService);

    existingAssets: AssetSummaryDto[] = [];
    filteredAssets: AssetSummaryDto[] = [];
    sitesById: Record<string, AssetSiteDesc> = {};

    displayedColumns: string[] = [
        'favorite',
        'assetName',
        'location',
        'actions',
    ];
    readonly columnFilters: SpTableColumnFilterConfig<AssetSummaryDto>[] = [
        { columnId: 'assetName', label: _('Asset'), type: 'text' },
        { columnId: 'location', label: _('Location'), type: 'enum' },
    ];

    @ViewChild(MatSort)
    sort: MatSort;

    dataSource: MatTableDataSource<AssetSummaryDto> =
        new MatTableDataSource<AssetSummaryDto>();

    hasWritePrivilege = false;

    assetFilter$: Subscription;
    assetData$: Subscription;
    currentFilterIds?: Set<string>;

    private assetFilterService = inject(SpAssetBrowserService);

    readonly favorites = inject(FavoritesStore);

    ngOnInit(): void {
        this.hasWritePrivilege = this.currentUserService.hasRole(
            UserPrivilege.PRIVILEGE_WRITE_ASSETS,
        );
        this.breadcrumbService.updateBreadcrumb(
            this.breadcrumbService.getRootLink(SpAssetRoutes.BASE),
        );

        this.dataSource.sortingDataAccessor = (asset, column) => {
            if (column === 'location') {
                return this.getLocationLabel(asset);
            }

            return asset[column];
        };

        this.assetData$ = this.assetBrowserService.assetData$.subscribe(
            assetData => {
                this.sitesById = Object.fromEntries(
                    (assetData?.sites ?? []).map(site => [site._id, site]),
                );
            },
        );

        this.loadAssets();

        this.assetFilter$ =
            this.assetFilterService.currentAssetFilter$.subscribe(filter => {
                const elementIdsSet = new Set<string>();

                if (
                    filter?.selectedAssets &&
                    Array.isArray(filter.selectedAssets)
                ) {
                    filter.selectedAssets.forEach(asset => {
                        if ((asset as SpAssetModel)?.elementId) {
                            elementIdsSet.add(
                                (asset as SpAssetModel)?.elementId,
                            );
                        }
                    });
                }

                this.currentFilterIds =
                    filter?.selectedAssets === undefined
                        ? undefined
                        : elementIdsSet;
                this.applyAssetFilters(this.currentFilterIds);
            });
    }

    ngOnDestroy(): void {
        this.assetFilter$?.unsubscribe();
        this.assetData$?.unsubscribe();
    }

    loadAssets(): void {
        this.assetService.getAssetSummary().subscribe(result => {
            this.existingAssets = result.resources.sort((a, b) =>
                a.assetName.localeCompare(b.assetName),
            );
            this.applyAssetFilters(this.currentFilterIds);
        });
    }

    applyAssetFilters(elementIds?: Set<string>): void {
        if (elementIds === undefined || elementIds.size === 0) {
            this.filteredAssets = this.existingAssets;
        } else {
            this.filteredAssets = this.existingAssets.filter(a =>
                elementIds.has(a.elementId),
            );
        }
        this.dataSource.sort = this.sort;
        this.dataSource.data = this.filteredAssets;
    }

    getLocationLabel(asset: AssetSummaryDto): string {
        if (asset.siteId) {
            return this.sitesById[asset.siteId]?.label ?? '-';
        }

        return '-';
    }

    createNewAsset() {
        const assetModel: SpAssetModel = {
            assetName: 'New Asset',
            assetDescription: '',
            assetLinks: [],
            imageId: undefined,
            assetId: this.idGeneratorService.generate(6),
            elementId: this.idGeneratorService.generate(24),
            appDocType: 'asset-management',
            removable: true,
            rev: undefined,
            assets: [],
            assetType: undefined,
            assetSite: undefined,
            additionalData: {},
            labelIds: [],
        };
        this.router.navigate(
            ['assets', 'details', assetModel.elementId, 'edit'],
            {
                state: {
                    assetModel,
                    isNewAsset: true,
                },
            },
        );
    }

    createFromExisting(asset: AssetSummaryDto): void {
        if (!this.hasWritePrivilege) {
            return;
        }
        this.assetService.getAsset(asset.elementId).subscribe(source => {
            const assetModel = copyAssetHierarchy(source, length =>
                this.idGeneratorService.generate(length),
            );
            assetModel.assetName = `${source.assetName} (${this.translateService.instant('Copy')})`;
            this.router.navigate(
                ['assets', 'details', assetModel.elementId, 'edit'],
                { state: { assetModel, isNewAsset: true } },
            );
        });
    }

    goToDetailsView(asset: AssetSummaryDto, editMode = false) {
        const mode = editMode && this.hasWritePrivilege ? 'edit' : 'view';
        this.router.navigate(['assets', 'details', asset.elementId, mode]);
    }

    deleteAsset(asset: AssetSummaryDto) {
        const dialogRef = this.dialog.open(ConfirmDialogComponent, {
            width: '500px',
            data: {
                title: this.translateService.instant(
                    'Are you sure you want to delete this asset?',
                ),
                subtitle: this.translateService.instant(
                    'This action cannot be reversed!',
                ),
                cancelTitle: this.translateService.instant('Cancel'),
                confirmTitle: this.translateService.instant('Delete Asset'),
            },
        });
        dialogRef.afterClosed().subscribe(result => {
            if (result === 'confirm') {
                this.assetService.deleteAsset(asset.elementId).subscribe(() => {
                    this.loadAssets();
                    this.assetBrowserService.refreshBrowserAssetData();
                });
            }
        });
    }

    moveAsset(assetSummary: AssetSummaryDto): void {
        this.assetService.getAsset(assetSummary.elementId).subscribe(asset => {
            const dialogRef = this.dialogService.open(
                MoveAssetDialogComponent,
                {
                    panelType: PanelType.SLIDE_IN_PANEL,
                    title: this.translateService.instant('Move asset'),
                    width: '42rem',
                    data: {
                        assetToMove: asset,
                        availableAssets: this.existingAssets.filter(
                            candidate =>
                                candidate.elementId !== asset.elementId,
                        ),
                    },
                },
            );

            dialogRef
                .afterClosed()
                .subscribe((result: MoveAssetDialogResult | undefined) => {
                    if (!result) {
                        return;
                    }

                    if (result.destination !== 'parent') {
                        return;
                    }

                    const assetWasMoved = moveAssetToParent(
                        result.targetAsset,
                        result.targetParentAssetId,
                        asset,
                        result.removeMovedAssetSite,
                    );
                    if (!assetWasMoved) {
                        return;
                    }

                    this.assetService
                        .updateAsset(result.targetAsset)
                        .pipe(
                            concatMap(() =>
                                this.assetService.deleteAsset(asset.elementId),
                            ),
                        )
                        .subscribe(() => {
                            this.loadAssets();
                            this.assetBrowserService.refreshBrowserAssetData();
                        });
                });
        });
    }

    showManageDialog(assetSummary: AssetSummaryDto) {
        this.assetService.getAsset(assetSummary.elementId).subscribe(asset => {
            const resource: ManageableAsset = {
                ...asset,
                name: asset.assetName,
                description: asset.assetDescription,
            };
            const resourceConfig: ObjectManageDialogResourceConfig<ManageableAsset> =
                {
                    resourceLabel: 'Asset',
                    nameLabel: 'Asset name',
                    descriptionLabel: 'Asset description',
                    nameProperty: 'name',
                    showResourceFields: this.hasWritePrivilege,
                    showAssetLinking: false,
                    saveResource: this.hasWritePrivilege
                        ? resource => {
                              const { name, description, ...assetToSave } =
                                  resource;
                              return this.assetService.updateAsset({
                                  ...assetToSave,
                                  assetName: name,
                                  assetDescription: description,
                              });
                          }
                        : undefined,
                };

            const dialogRef = this.dialogService.open(
                ObjectManageDialogComponent,
                {
                    panelType: PanelType.SLIDE_IN_PANEL,
                    title: this.translateService.instant('Manage'),
                    width: '50vw',
                    data: {
                        objectInstanceId: resource.elementId,
                        resource,
                        saveMode: 'immediate',
                        resourceConfig,
                        headerTitle:
                            this.translateService.instant('Manage Asset ') +
                            resource.assetName,
                    },
                },
            );

            dialogRef.afterClosed().subscribe(refresh => {
                if (refresh) {
                    this.loadAssets();
                    this.assetBrowserService.refreshBrowserAssetData();
                }
            });
        });
    }
}
