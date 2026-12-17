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

import '@angular/compiler';
import {
    AssetConstants,
    AssetSiteDesc,
    SpAsset,
} from '@streampipes/platform-services';
import { BehaviorSubject, of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import {
    AssetBrowserData,
    AssetFilter,
    getAssetAreas,
} from './asset-browser.model';
import { SpAssetBrowserService } from './asset-browser.service';

describe('SpAssetBrowserService area filters', () => {
    const sites: AssetSiteDesc[] = [
        {
            _id: 'north',
            label: 'North',
            appDocType: 'sites',
            areas: ['Hall', 'Warehouse'],
        },
        { _id: 'south', label: 'South', appDocType: 'sites', areas: ['Hall'] },
    ];

    function asset(id: string, siteId?: string, area?: string): SpAsset {
        return {
            assetId: id,
            assetName: id,
            assetSite: siteId ? { siteId, area } : undefined,
            assetLinks: [{ linkType: 'pipeline', resourceId: id }],
            assets: [],
        } as SpAsset;
    }

    function setup() {
        const data: AssetBrowserData = {
            sites,
            assets: [
                asset('north-hall', 'north', 'Hall'),
                asset('warehouse', 'north', 'Warehouse'),
                asset('south-hall', 'south', 'Hall'),
                asset('no-area', 'north'),
                asset('no-site'),
            ],
            assetLinks: [],
            labels: [],
        };
        const filters: AssetFilter = {
            selectedSites: [...sites],
            selectedAreas: getAssetAreas(sites, data.assets),
            selectedAssetModels: [...data.assets],
            selectedTypes: [],
            selectedLabels: [],
        };
        const service = Object.create(
            SpAssetBrowserService.prototype,
        ) as SpAssetBrowserService;
        let currentSites = sites;
        Object.assign(service, {
            loadedAssetData: data,
            assetData$: new BehaviorSubject(data),
            filter$: new BehaviorSubject(filters),
            currentAssetFilter$: new BehaviorSubject(undefined),
            activeAssetLink: 'pipeline',
            typeService: { getTypeDescriptions: () => [] },
            assetService: { getAllAssets: () => of(data.assets) },
            genericStorageService: {
                getAllDocuments: (documentType: string) =>
                    of(
                        documentType === AssetConstants.ASSET_SITES_APP_DOC_NAME
                            ? currentSites
                            : [],
                    ),
            },
        });
        return {
            service,
            filters,
            data,
            refresh: (newSites: AssetSiteDesc[]) => {
                currentSites = newSites;
                service.loadAssetData();
            },
        };
    }

    it('matches both site and area and includes resources of child assets', () => {
        const { service, filters, data } = setup();
        data.assets[0].assets = [asset('child')];
        filters.selectedAreas = [{ siteId: 'north', area: 'Hall' }];
        service.applyFilters(filters);
        const result = service.currentAssetFilter$.value;
        expect(result.selectedAssets.map(a => a.assetId)).toEqual([
            'north-hall',
        ]);
        expect(result.activeElementIds).toEqual(
            new Set(['north-hall', 'child']),
        );
        expect(result.filterActive).toBe(true);
        expect(result.selectedAssetCount).toBe(1);
        expect(data.assets).toHaveLength(5);
    });

    it('combines multiple areas with the site filter', () => {
        const { service, filters } = setup();
        filters.selectedAreas = [
            { siteId: 'north', area: 'Hall' },
            { siteId: 'south', area: 'Hall' },
        ];
        filters.selectedSites = [sites[1]];
        service.applyFilters(filters);
        expect(
            service.currentAssetFilter$.value.selectedAssets.map(
                a => a.assetId,
            ),
        ).toEqual(['south-hall']);
    });

    it('returns no resources for None and resets to all resources including unassigned assets', () => {
        const { service, filters, data } = setup();
        filters.selectedAreas = [];
        service.applyFilters(filters);
        expect(service.currentAssetFilter$.value.selectedAssets).toEqual([]);
        expect(service.currentAssetFilter$.value.filterActive).toBe(true);
        service.resetFilters();
        expect(service.filter$.value.selectedAreas).toEqual(
            getAssetAreas(sites, data.assets),
        );
        expect(service.currentAssetFilter$.value.filterActive).toBe(false);
        expect(service.currentAssetFilter$.value.selectedAssets).toHaveLength(
            5,
        );
    });

    it('preserves compatibility with filters without an area selection', () => {
        const { service, filters } = setup();
        delete filters.selectedAreas;
        service.applyFilters(filters);
        expect(service.currentAssetFilter$.value.filterActive).toBe(false);
    });

    it('preserves a partial selection on refresh and removes deleted areas', () => {
        const { service, filters, refresh } = setup();
        filters.selectedAreas = [{ siteId: 'north', area: 'Hall' }];
        refresh([{ ...sites[0], areas: ['Hall', 'New area'] }, sites[1]]);
        expect(service.filter$.value.selectedAreas).toEqual(
            filters.selectedAreas,
        );
        refresh([{ ...sites[0], areas: ['New area'] }, sites[1]]);
        expect(service.filter$.value.selectedAreas).toEqual([]);
    });

    it('selects new areas on refresh when all areas were selected', () => {
        const { service, refresh, data } = setup();
        data.assets = [...data.assets, asset('new', 'north', 'New area')];
        refresh([
            { ...sites[0], areas: ['Hall', 'Warehouse', 'New area'] },
            sites[1],
        ]);
        expect(service.filter$.value.selectedAreas).toHaveLength(4);
    });

    it('does not offer unused configured areas after refresh', () => {
        const { service, refresh } = setup();
        refresh([
            { ...sites[0], areas: ['Hall', 'Warehouse', 'Empty Hall'] },
            sites[1],
        ]);
        expect(service.filter$.value.selectedAreas).toHaveLength(3);
        expect(service.currentAssetFilter$.value.filterActive).toBe(false);
    });

    it('treats All as all used areas within the selected sites, including unassigned assets', () => {
        const { service, filters } = setup();
        filters.selectedSites = [sites[0]];
        filters.selectedAreas = [
            { siteId: 'north', area: 'Hall' },
            { siteId: 'north', area: 'Warehouse' },
        ];
        service.applyFilters(filters);
        expect(
            service.currentAssetFilter$.value.selectedAssets.map(
                a => a.assetId,
            ),
        ).toEqual(['north-hall', 'warehouse', 'no-area']);
    });

    it('refreshes area selections within the selected sites only', () => {
        const { service, filters, refresh } = setup();
        filters.selectedSites = [sites[0]];
        filters.selectedAreas = [
            { siteId: 'north', area: 'Hall' },
            { siteId: 'north', area: 'Warehouse' },
        ];
        refresh(sites);
        expect(service.filter$.value.selectedAreas).toEqual(
            filters.selectedAreas,
        );
    });

    it('keeps filtering usable for sites without configured areas', () => {
        const { service, refresh } = setup();
        refresh([
            { ...sites[0], areas: [] },
            { ...sites[1], areas: undefined },
        ]);
        expect(service.filter$.value.selectedAreas).toEqual([]);
        expect(service.currentAssetFilter$.value.filterActive).toBe(false);
    });
});
