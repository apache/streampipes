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
import { BehaviorSubject } from 'rxjs';
import { describe, it, expect } from 'vitest';
import { CurrentUserService } from '../../services/current-user.service';
import { AssetContextStore } from './asset-context-store.service';
import { AssetBrowserData } from './asset-browser.model';
import { SpAssetBrowserService } from './asset-browser.service';
import { SpAssetContextFilterComponent } from './asset-context-filter.component';

describe('Standalone asset context', () => {
    it('shares selections across views while counting their own constraints', () => {
        const rows = [
            { assetId: 'a', assetName: 'A' },
            { assetId: 'b', assetName: 'B' },
        ];
        const assetData$ = new BehaviorSubject({
            assets: rows,
            sites: [],
            labels: [],
            assetLinks: [],
        } as unknown as AssetBrowserData);
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                {
                    provide: CurrentUserService,
                    useValue: {
                        getCurrentUser: () => ({ username: 'test-user' }),
                    },
                },
                { provide: SpAssetBrowserService, useValue: { assetData$ } },
            ],
        });
        const setup = (id: string) => {
            const fixture = TestBed.createComponent(
                SpAssetContextFilterComponent,
            );
            fixture.componentRef.setInput('rows', rows);
            fixture.componentRef.setInput('viewId', id);
            fixture.componentRef.setInput(
                'countFilter',
                (row: { assetId: string }) => row.assetId === 'a',
            );
            let visible: string[] = [];
            fixture.componentInstance.filtered.subscribe(
                result => (visible = result.map(row => row.assetId)),
            );
            fixture.detectChanges();
            return {
                fixture,
                service: fixture.componentInstance.service,
                ids: () => visible,
            };
        };
        const first = setup('plants');
        const other = setup('map');
        expect(first.ids()).toEqual(['a', 'b']);
        expect(first.service.assetCounts().counts.get('asset').has('b')).toBe(
            false,
        );
        first.service.setContext({ asset: ['b'] });
        first.fixture.detectChanges();
        expect(first.ids()).toEqual(['b']);
        other.fixture.detectChanges();
        expect(other.ids()).toEqual(['b']);
        expect(
            JSON.parse(localStorage.getItem('sp-asset-context-v1-test-user'))
                .context,
        ).toEqual({ asset: ['b'] });
        expect(first.service.resultCount().shown).toBe(0);
        first.fixture.destroy();
        const restored = setup('plants');
        expect(restored.ids()).toEqual(['b']);
        restored.service.clearAll();
        restored.fixture.detectChanges();
        expect(restored.ids()).toEqual(['a', 'b']);
        const store = TestBed.inject(AssetContextStore);
        store.save({ unassigned: true });
        restored.fixture.detectChanges();
        expect(restored.ids()).toEqual(['a', 'b']);
        expect(store.selection).toEqual({ unassigned: true });
        localStorage.removeItem('sp-asset-context-v1-test-user');
    });
});
