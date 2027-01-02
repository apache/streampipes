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

import { describe, it, expect } from 'vitest';
import {
    AssetContextIndex,
    countAssets,
    matchesAsset,
} from './asset-context-index';
import { AssetBrowserData } from './asset-browser.model';

describe('Asset context paths', () => {
    const link = { linkType: 'pipeline', resourceId: 'shared' };
    const data = {
        sites: [
            { _id: 'a', label: 'North' },
            { _id: 'b', label: 'South' },
        ],
        labels: [
            { _id: 'cold', label: 'Cold' },
            { _id: 'hot', label: 'Hot' },
        ],
        assets: [
            {
                assetId: 'one',
                elementId: 'doc',
                assetName: 'Press',
                assetSite: { siteId: 'a', area: 'Hall' },
                labelIds: ['cold'],
                assets: [
                    {
                        assetName: 'Motor',
                        assetType: { isa95AssetType: 'UNIT' },
                        assetLinks: [link, link],
                    },
                    { assetName: 'Pump', labelIds: ['hot'] },
                ],
            },
            {
                assetId: 'two',
                assetName: 'Mill',
                assetSite: { siteId: 'b', area: 'Hall' },
                labelIds: ['hot'],
                assetLinks: [link],
            },
        ],
    } as unknown as AssetBrowserData;
    const index = new AssetContextIndex(data, [
        { label: 'Unit', type: 'UNIT' },
    ]);
    const paths = index.paths('shared', 'pipeline');
    it('requires all criteria at one linked node with inherited labels', () => {
        expect(matchesAsset(paths, { site: ['a'], label: ['hot'] })).toBe(
            false,
        );
        expect(matchesAsset(paths, { site: ['a', 'b'], label: ['hot'] })).toBe(
            true,
        );
        expect(matchesAsset(paths, { type: ['UNIT'], label: ['cold'] })).toBe(
            true,
        );
        expect(matchesAsset(paths, { type: ['UNIT'], label: ['hot'] })).toBe(
            false,
        );
        expect(paths[0].name).toBe('Press / Motor');
        expect(matchesAsset(index.paths('one'), { label: ['hot'] })).toBe(true);
        expect(index.paths('doc', undefined, true)).toBe(index.paths('one'));
    });
    it('keeps unlinked resources until a criterion is active', () => {
        expect(matchesAsset([], {})).toBe(true);
        expect(matchesAsset([], { asset: ['one'] })).toBe(false);
        expect(matchesAsset(paths, { unassigned: true })).toBe(false);
        expect(
            matchesAsset(index.paths('shared', 'chart'), { unassigned: true }),
        ).toBe(true);
    });
    it('scopes equally named areas to sites and removes stale IDs', () => {
        const [north, south] = index.options.area;
        expect(north.label).toBe('Hall · North');
        expect(
            index.normalize(
                { site: ['b'], area: [north.id, south.id], asset: ['gone'] },
                true,
            ),
        ).toEqual({ site: ['b'], area: [south.id] });
        expect(matchesAsset(paths, { site: ['b'], area: [north.id] })).toBe(
            false,
        );
    });
    it('counts unique rows per option excluding its own category', () => {
        const { counts, unassigned } = countAssets(
            [paths, []],
            {
                label: ['hot'],
                site: ['a'],
            },
            index.options.area,
        );
        expect(counts.get('label').get('cold')).toBe(1);
        expect(counts.get('label').get('hot')).toBeUndefined();
        expect(counts.get('site').get('b')).toBe(1);
        expect(unassigned).toBe(1);
    });
    it('counts sites according to the areas that survive selection', () => {
        const area = [index.options.area[0].id];
        const rows = [index.paths('one'), index.paths('two')];
        const sites = (site?: string[]) =>
            countAssets(rows, { site, area }, index.options.area).counts.get(
                'site',
            );
        expect(sites().get('b')).toBe(1);
        expect(sites(['a']).get('a')).toBe(1);
        expect(sites(['a']).has('b')).toBe(false);
        expect(sites(['a', 'b']).has('b')).toBe(false);
    });

    it('only migrates unambiguous single-category lists', () => {
        expect(index.migrate(['North', 'South'])).toEqual({ site: ['a', 'b'] });
        expect(index.migrate(['North', 'Press'])).toBeUndefined();
        expect(index.migrate(['missing'])).toBeUndefined();
        const duplicate = new AssetContextIndex(
            { ...data, assets: [...data.assets, data.assets[0]] },
            [],
        );
        expect(duplicate.migrate(['Press'])).toBeUndefined();
    });
});
