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

import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { AssetSiteDesc, SpAsset } from '@streampipes/platform-services';
import { beforeEach, describe, expect, it } from 'vitest';
import { AssetFilter } from '../../../asset-browser.model';
import { AssetBrowserFilterAreasComponent } from './asset-browser-filter-areas.component';

describe('AssetBrowserFilterAreasComponent', () => {
    const sites: AssetSiteDesc[] = [
        {
            _id: 'north',
            label: 'North',
            appDocType: 'asset-sites',
            areas: ['Hall', 'Warehouse', 'Empty Hall'],
        },
        {
            _id: 'south',
            label: 'South',
            appDocType: 'asset-sites',
            areas: ['Hall'],
        },
        {
            _id: 'remote',
            label: 'Remote',
            appDocType: 'asset-sites',
            areas: [],
        },
    ];
    const areas = [
        { siteId: 'north', area: 'Hall' },
        { siteId: 'north', area: 'Warehouse' },
        { siteId: 'south', area: 'Hall' },
    ];
    const assets = areas.map(assetSite => ({ assetSite })) as SpAsset[];

    beforeEach(() => {
        TestBed.configureTestingModule({
            imports: [AssetBrowserFilterAreasComponent],
            providers: [provideTranslateService()],
        });
    });

    function setup(selectedAreas = [...areas]) {
        const fixture = TestBed.createComponent(
            AssetBrowserFilterAreasComponent,
        );
        const filters: AssetFilter = {
            selectedSites: [...sites],
            selectedAreas,
            selectedAssetModels: assets,
            selectedTypes: [],
            selectedLabels: [],
        };
        fixture.componentRef.setInput('sites', filters.selectedSites);
        fixture.componentRef.setInput('assets', assets);
        fixture.componentRef.setInput('activeFilters', filters);
        fixture.detectChanges();
        const setSites = (selected: AssetSiteDesc[]) => {
            filters.selectedSites = selected;
            fixture.componentRef.setInput('sites', selected);
            fixture.detectChanges();
        };
        return {
            fixture,
            component: fixture.componentInstance,
            filters,
            setSites,
        };
    }

    it('shows only areas used by assets and omits empty site groups', () => {
        const { component } = setup();
        expect(component.areas).toEqual(areas);
        expect(component.areaGroups.map(group => group.site._id)).toEqual([
            'north',
            'south',
        ]);
    });

    it.each([
        ['no sites', []],
        ['a site without used areas', [sites[2]]],
    ])(
        'disables area controls for %s and enables them when areas become available',
        (_description, selectedSites) => {
            const { fixture, setSites } = setup();
            const select = fixture.nativeElement.querySelector(
                'mat-select',
            ) as HTMLElement;
            const buttons = Array.from(
                fixture.nativeElement.querySelectorAll('button'),
            ) as HTMLButtonElement[];
            setSites(selectedSites);
            expect(select.getAttribute('aria-disabled')).toBe('true');
            expect(select.textContent).toContain('No areas available');
            expect(buttons).toHaveLength(2);
            expect(buttons.every(button => button.disabled)).toBe(true);
            setSites([sites[0]]);
            expect(select.getAttribute('aria-disabled')).toBe('false');
            expect(select.textContent).not.toContain('No areas available');
            expect(buttons.every(button => !button.disabled)).toBe(true);
        },
    );

    it('adapts All when sites are narrowed and expanded', () => {
        const { component, filters, setSites } = setup();
        setSites([sites[0]]);
        expect(component.areas).toEqual(areas.slice(0, 2));
        expect(filters.selectedAreas).toEqual(areas.slice(0, 2));
        setSites(sites);
        expect(filters.selectedAreas).toEqual(areas);
    });

    it('preserves partial selections when opening and removes hidden selections when sites change', () => {
        const { component, filters, setSites } = setup([areas[0], areas[2]]);
        expect(filters.selectedAreas).toEqual([areas[0], areas[2]]);
        setSites([sites[0]]);
        expect(filters.selectedAreas).toEqual([areas[0]]);
        component.selectAll();
        expect(filters.selectedAreas).toEqual(areas.slice(0, 2));
    });

    it('preserves None when expanding sites', () => {
        const { component, filters, setSites } = setup();
        setSites([sites[0]]);
        component.selectNone();
        setSites(sites);
        expect(filters.selectedAreas).toEqual([]);
    });

    it.each([
        ['no sites', []],
        ['a site without areas', [sites[2]]],
    ])(
        'preserves explicit None after reselecting a site from %s',
        (_description, selectedSites) => {
            const { component, filters, setSites } = setup();
            setSites(selectedSites);
            component.selectNone();
            setSites([sites[0]]);
            expect(component.areas).toEqual(areas.slice(0, 2));
            expect(filters.selectedAreas).toEqual([]);
        },
    );

    it('preserves None through clearing and reselecting sites', () => {
        const { component, filters, setSites } = setup();
        component.selectNone();
        setSites([]);
        setSites([sites[0]]);
        expect(filters.selectedAreas).toEqual([]);
        component.selectAll();
        expect(filters.selectedAreas).toEqual(areas.slice(0, 2));
    });

    it('shows no areas when no sites or sites without used areas are selected', () => {
        const { component, filters, setSites } = setup();
        setSites([]);
        expect(component.areas).toEqual([]);
        expect(filters.selectedAreas).toEqual([]);
        setSites([sites[2]]);
        expect(component.areaGroups).toEqual([]);
        setSites(sites);
        expect(filters.selectedAreas).toEqual([]);
    });
});
