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

import { Injectable, inject } from '@angular/core';
import { _ } from '@ngx-translate/core';
import {
    Isa95TypeDesc,
    Isa95TypeService,
    SpAsset,
    SpAssetModel,
} from '@streampipes/platform-services';
import { AssetBrowserData } from './asset-browser.model';

export const FACETS = [
    { key: 'site', label: _('Site'), icon: 'location_on' },
    { key: 'area', label: _('Area'), icon: 'grid_view' },
    { key: 'asset', label: _('Asset'), icon: 'account_tree' },
    { key: 'type', label: _('Asset Type'), icon: 'category' },
    { key: 'label', label: _('Label'), icon: 'label' },
] as const;
export type Facet = (typeof FACETS)[number]['key'];
export type AssetSelection = Partial<Record<Facet, string[]>> & {
    unassigned?: boolean;
};
export interface AssetOption {
    id: string;
    label: string;
    siteId?: string;
    area?: string;
}
export type AssetPath = Record<Facet, string[]> & { name: string };

// Stored data may be read before the asset catalog is available.
export function readAssetSelection(raw: unknown): AssetSelection | undefined {
    if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return undefined;
    const saved = raw as Record<string, unknown>;
    if (saved.unassigned === true) return { unassigned: true };
    const selection: AssetSelection = {};
    for (const { key } of FACETS) {
        const values = saved[key];
        if (!Array.isArray(values)) continue;
        const ids = values.filter(
            (id): id is string => typeof id === 'string' && id.length > 0,
        );
        if (ids.length) selection[key] = [...new Set(ids)];
    }
    return selection;
}

export function activeSelection(selection: AssetSelection): boolean {
    return (
        !!selection?.unassigned || FACETS.some(f => selection?.[f.key]?.length)
    );
}

export function matchesPath(
    path: AssetPath,
    selection: AssetSelection,
    except?: Facet,
): boolean {
    return FACETS.every(
        ({ key }) =>
            key === except ||
            !selection[key]?.length ||
            selection[key].some(id => path[key].includes(id)),
    );
}

export function matchesAsset(
    paths: AssetPath[],
    selection: AssetSelection,
): boolean {
    return selection?.unassigned
        ? !paths.length
        : !activeSelection(selection) ||
              paths.some(p => matchesPath(p, selection));
}

/** Each entry is one node, never a union of attributes of unrelated links. */
export class AssetContextIndex {
    readonly options: Record<Facet, AssetOption[]>;
    private readonly models = new Map<string, AssetPath[]>();
    private readonly elements = new Map<string, AssetPath[]>();
    private readonly links = new Map<string, Map<string, AssetPath[]>>();

    constructor(data: AssetBrowserData, types: Isa95TypeDesc[]) {
        const sites = new Map(data.sites.map(s => [s._id, s.label]));
        const areas = new Map<string, AssetOption>();
        for (const root of data.assets) {
            const paths: AssetPath[] = [];
            this.models.set(root.assetId, paths);
            const elementId = (root as SpAssetModel).elementId;
            if (elementId) this.elements.set(elementId, paths);
            const { siteId, area } = root.assetSite ?? {};
            const areaId = JSON.stringify([siteId, area]);
            if (area && sites.has(siteId))
                areas.set(areaId, {
                    id: areaId,
                    label: area + ' · ' + sites.get(siteId),
                    area,
                    siteId,
                });
            const visit = (node: SpAsset, parent?: AssetPath) => {
                const type = node.assetType?.isa95AssetType;
                const path: AssetPath = {
                    name: parent
                        ? parent.name + ' / ' + node.assetName
                        : node.assetName,
                    site: siteId ? [siteId] : [],
                    area: area ? [areaId] : [],
                    asset: [root.assetId],
                    type: type ? [type] : [],
                    label: [
                        ...new Set([
                            ...(parent?.label ?? []),
                            ...(node.labelIds ?? []),
                        ]),
                    ],
                };
                paths.push(path);
                for (const { linkType, resourceId } of node.assetLinks ?? []) {
                    const byId =
                        this.links.get(linkType) ??
                        new Map<string, AssetPath[]>();
                    this.links.set(linkType, byId);
                    if (!byId.has(resourceId)) byId.set(resourceId, []);
                    byId.get(resourceId).push(path);
                }
                node.assets?.forEach(child => visit(child, path));
            };
            visit(root);
        }
        this.options = {
            site: data.sites.map(s => ({ id: s._id, label: s.label })),
            area: [...areas.values()],
            asset: data.assets.map(a => ({
                id: a.assetId,
                label: a.assetName,
            })),
            type: types.map(t => ({ id: t.type, label: t.label })),
            label: data.labels
                .filter(l => !!l._id)
                .map(l => ({ id: l._id, label: l.label })),
        };
        for (const options of Object.values(this.options))
            options.sort((a, b) => a.label.localeCompare(b.label));
    }

    paths(id: string, linkType?: string, byElementId = false): AssetPath[] {
        return (
            (linkType
                ? this.links.get(linkType)
                : byElementId
                  ? this.elements
                  : this.models
            )?.get(id) ?? []
        );
    }

    available(key: Facet, selection: AssetSelection): AssetOption[] {
        return key === 'area' && selection.site?.length
            ? this.options.area.filter(a => selection.site.includes(a.siteId))
            : this.options[key];
    }

    normalize(raw: AssetSelection, allowUnassigned: boolean): AssetSelection {
        if (raw?.unassigned === true && allowUnassigned)
            return { unassigned: true };
        const selection: AssetSelection = {};
        for (const { key } of FACETS) {
            if (!Array.isArray(raw?.[key])) continue;
            const valid = new Set(
                this.available(key, selection).map(o => o.id),
            );
            const ids = [...new Set(raw[key].filter(id => valid.has(id)))];
            if (ids.length) selection[key] = ids;
        }
        return selection;
    }

    /** A legacy union can only be represented within a single category. */
    migrate(values: string[]): AssetSelection | undefined {
        const result: AssetSelection = {};
        for (const value of values) {
            const hits = FACETS.filter(f =>
                ['site', 'asset', 'label'].includes(f.key),
            ).flatMap(({ key }) =>
                this.options[key]
                    .filter(o => o.label === value)
                    .map(o => ({ key, id: o.id })),
            );
            if (hits.length !== 1) return undefined;
            const { key, id } = hits[0];
            (result[key] ??= []).push(id);
        }
        return Object.keys(result).length === 1 ? result : undefined;
    }
}

/** Count each resource only once per value, even with repeated links. */
export function countAssets(
    rows: AssetPath[][],
    selection: AssetSelection,
    areas: AssetOption[],
) {
    const counts = new Map<Facet, Map<string, number>>();
    // Only the first site selection can discard a previously selected area.
    // Adding another site keeps all areas of the sites already selected.
    const selectedAreas = new Set(selection.area);
    const areaSites =
        !selection.site?.length && selectedAreas.size
            ? new Set(
                  areas
                      .filter(area => selectedAreas.has(area.id))
                      .map(area => area.siteId),
              )
            : undefined;
    const otherSites = { ...selection, area: undefined };
    for (const { key } of FACETS) {
        const byId = new Map<string, number>();
        counts.set(key, byId);
        for (const paths of rows) {
            const ids = new Set<string>();
            for (const path of paths) {
                const criteria =
                    key === 'site' &&
                    areaSites?.size &&
                    !areaSites.has(path.site[0])
                        ? otherSites
                        : selection;
                if (matchesPath(path, criteria, key))
                    path[key].forEach(id => ids.add(id));
            }
            ids.forEach(id => byId.set(id, (byId.get(id) ?? 0) + 1));
        }
    }
    return { counts, unassigned: rows.filter(paths => !paths.length).length };
}

@Injectable({ providedIn: 'root' })
export class AssetCatalog {
    private readonly types = inject(Isa95TypeService);
    private readonly cache = new WeakMap<AssetBrowserData, AssetContextIndex>();
    index(data?: AssetBrowserData) {
        if (!data) return undefined;
        if (!this.cache.has(data))
            this.cache.set(
                data,
                new AssetContextIndex(data, this.types.getTypeDescriptions()),
            );
        return this.cache.get(data);
    }
}
