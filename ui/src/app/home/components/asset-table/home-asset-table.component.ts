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
    Input,
    OnChanges,
    OnInit,
    SimpleChanges,
    ViewChild,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    AssetLinkType,
    AssetSiteDesc,
    Isa95TypeService,
    LocationConfig,
    SpAssetModel,
} from '@streampipes/platform-services';
import { MatIcon } from '@angular/material/icon';
import { MatSort, MatSortHeader } from '@angular/material/sort';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import { Router } from '@angular/router';
import {
    SpLabelComponent,
    SpTableColumnFilterComponent,
    SpTableColumnFilterConfig,
    SpTableComponent,
} from '@streampipes/shared-ui';
import { AssetTableLinkPreviewComponent } from './asset-table-link-preview/asset-table-link-preview.component';
import { _, TranslatePipe } from '@ngx-translate/core';
import { FavoriteToggleComponent } from '../../../favorites/favorite-toggle.component';
import { FavoritesStore } from '../../../favorites/favorites.store';

@Component({
    selector: 'sp-home-asset-table',
    host: { class: 'flex-row' },
    templateUrl: './home-asset-table.component.html',
    styleUrls: ['./home-asset-table.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpTableComponent,
        MatSort,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatSortHeader,
        MatIcon,
        MatCellDef,
        MatCell,
        SpLabelComponent,
        AssetTableLinkPreviewComponent,
        TranslatePipe,
        FavoriteToggleComponent,
        SpTableColumnFilterComponent,
    ],
})
export class HomeAssetTableComponent implements OnInit, OnChanges {
    @Input()
    locationConfig: LocationConfig;

    @Input()
    assets: SpAssetModel[] = [];

    @Input()
    sites: Record<string, AssetSiteDesc> = {};

    @Input()
    assetLinkTypes: Record<string, AssetLinkType> = {};

    displayedColumns: string[] = [
        'favorite',
        'assetName',
        'assetType',
        'location',
        'area',
        'assetLinks',
    ];

    // Cells show "-" for missing values, which the filters treat as empty.
    readonly columnFilters: SpTableColumnFilterConfig<SpAssetModel>[] = [
        { columnId: 'assetName', label: _('Asset'), type: 'text' },
        {
            columnId: 'assetType',
            label: _('Type'),
            type: 'enum',
            value: asset =>
                asset.assetType?.isa95AssetType
                    ? this.getIsa95Type(asset)
                    : undefined,
        },
        {
            columnId: 'location',
            label: _('Location'),
            type: 'enum',
            value: asset =>
                asset.assetSite?.siteId
                    ? this.sites[asset.assetSite.siteId]?.label
                    : undefined,
        },
        {
            columnId: 'area',
            label: _('Area'),
            type: 'enum',
            value: asset => asset.assetSite?.area || undefined,
        },
    ];

    @ViewChild(SpTableComponent, { static: true })
    table: SpTableComponent<SpAssetModel>;

    @ViewChild(MatSort)
    sort: MatSort;

    dataSource: MatTableDataSource<SpAssetModel> =
        new MatTableDataSource<SpAssetModel>();

    private isa95TypeService = inject(Isa95TypeService);
    private router = inject(Router);

    readonly favorites = inject(FavoritesStore);

    ngOnInit() {
        this.dataSource.sortingDataAccessor = (assetModel, column) => {
            if (column === 'assetType') {
                return assetModel.assetType?.isa95AssetType;
            } else if (column === 'location') {
                return this.getSite(assetModel);
            } else if (column === 'area') {
                return assetModel.assetSite?.area || '-';
            }
            return assetModel[column];
        };
    }

    ngOnChanges(_changes: SimpleChanges) {
        this.dataSource.data = this.assets;
        setTimeout(() => {
            this.dataSource.sort = this.sort;
        });
    }

    getIsa95Type(asset: SpAssetModel): string {
        return this.isa95TypeService.toLabel(asset.assetType?.isa95AssetType);
    }

    getSite(asset: SpAssetModel): string {
        if (!asset.assetSite?.siteId) {
            return '-';
        } else {
            return this.sites[asset.assetSite.siteId]?.label || '-';
        }
    }

    navigateToAsset(asset: SpAssetModel): void {
        this.router.navigate(['assets', 'details', asset.elementId, 'view']);
    }
}
