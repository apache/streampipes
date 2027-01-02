/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

export class FilterBtns {
    /**
     * Filter button in the header of the asset context column. The column is
     * called `location` in the asset overview and `assetContext` elsewhere.
     */
    public static assetContextFilterBtn() {
        return cy.get(
            '[data-cy=sp-table-column-filter-assetContext], [data-cy=sp-table-column-filter-location]',
            { timeout: 10000 },
        );
    }

    public static filterPanel() {
        return cy.dataCy('sp-table-column-filter-panel');
    }

    public static resetFilterBtn() {
        return cy.dataCy('sp-table-column-filter-clear');
    }

    public static closeFilterPanelBtn() {
        return cy.dataCy('sp-table-column-filter-done');
    }

    public static facetBtn(facet: AssetFilterFacet) {
        return cy.dataCy(`sp-filter-facet-${facet}`, { timeout: 10000 });
    }

    public static optionCheckbox(id: string) {
        return cy
            .dataCy(`sp-table-column-filter-option-${id}`)
            .find('input[type="checkbox"]');
    }

    /** Matches the whole label, as option IDs are generated for most facets. */
    public static optionCheckboxByLabel(label: string) {
        return cy
            .dataCy('sp-table-column-filter-option-', {}, true)
            .find('span')
            .filter((_, element) => element.textContent.trim() === label)
            .siblings('input[type="checkbox"]');
    }
}

export type AssetFilterFacet = 'site' | 'area' | 'asset' | 'type' | 'label';
