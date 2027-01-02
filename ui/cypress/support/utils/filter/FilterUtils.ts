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

import { AssetFilterFacet, FilterBtns } from './FilterBtns';

/** Filters overview tables by asset context. Selections apply immediately. */
export class FilterUtils {
    public static clearFilter() {
        this.openFilterPanel();
        FilterBtns.resetFilterBtn().click();
        this.closeFilterPanel();
    }

    public static filterAssets(assetNames: string[]) {
        this.selectByLabel('asset', assetNames);
    }

    public static filterSites(siteNames: string[]) {
        this.selectByLabel('site', siteNames);
    }

    public static filterLabels(labelNames: string[]) {
        this.selectByLabel('label', labelNames);
    }

    /** Expects ISA-95 type IDs such as `WORK_CELL`, not their display names. */
    public static filterTypes(typeIds: string[]) {
        this.openFacet('type');
        typeIds.forEach(id => FilterBtns.optionCheckbox(id).check());
        this.closeFilterPanel();
    }

    private static selectByLabel(facet: AssetFilterFacet, labels: string[]) {
        this.openFacet(facet);
        labels.forEach(label =>
            FilterBtns.optionCheckboxByLabel(label).check(),
        );
        this.closeFilterPanel();
    }

    private static openFacet(facet: AssetFilterFacet) {
        this.openFilterPanel();
        FilterBtns.facetBtn(facet).click();
    }

    private static openFilterPanel() {
        FilterBtns.assetContextFilterBtn().click();
        FilterBtns.filterPanel().should('be.visible');
    }

    private static closeFilterPanel() {
        FilterBtns.closeFilterPanelBtn().click();
        FilterBtns.filterPanel().should('not.exist');
    }
}
