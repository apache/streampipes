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
    AssetLinkType,
    AssetSiteDesc,
    Isa95TypeDesc,
    SpAsset,
    SpLabel,
} from '@streampipes/platform-services';

export interface AssetBrowserData {
    assets: SpAsset[];
    assetLinks: AssetLinkType[];
    sites: AssetSiteDesc[];
    labels: SpLabel[];
}

export interface AssetAreaFilter {
    siteId: string;
    area: string;
}

export function getAssetAreas(
    sites: AssetSiteDesc[],
    assets: SpAsset[],
): AssetAreaFilter[] {
    return sites.flatMap(site =>
        (site.areas ?? [])
            .filter(area =>
                assets.some(
                    asset =>
                        asset.assetSite?.siteId === site._id &&
                        asset.assetSite?.area === area,
                ),
            )
            .map(area => ({ siteId: site._id, area })),
    );
}

export interface AssetFilter {
    selectedAreas?: AssetAreaFilter[];
    selectedSites: AssetSiteDesc[];
    selectedTypes: Isa95TypeDesc[];
    selectedLabels: SpLabel[];
    selectedAssetModels: SpAsset[];
}

export interface FilterResult {
    filterActive: boolean;
    filterDisabled: boolean;
    activeElementIds?: Set<string>;
    currentAssetLink?: string;
    selectedAssets?: SpAsset[];
    allAssetCount?: number;
    selectedAssetCount?: number;
}
