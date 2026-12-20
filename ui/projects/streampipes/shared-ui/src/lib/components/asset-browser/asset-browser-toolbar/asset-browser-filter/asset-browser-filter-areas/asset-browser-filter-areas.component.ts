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
    Input,
    OnChanges,
    SimpleChanges,
    ChangeDetectionStrategy,
} from '@angular/core';
import { AssetSiteDesc, SpAsset } from '@streampipes/platform-services';
import {
    AssetAreaFilter,
    AssetFilter,
    getAssetAreas,
} from '../../../asset-browser.model';
import { AssetBrowserFilterOuterComponent } from '../asset-browser-filter-outer/asset-browser-filter-outer.component';
import { MatFormField } from '@angular/material/form-field';
import { MatOptgroup, MatOption, MatSelect } from '@angular/material/select';
import { TranslatePipe } from '@ngx-translate/core';
import { FormsModule } from '@angular/forms';

@Component({
    selector: 'sp-asset-browser-filter-areas',
    templateUrl: 'asset-browser-filter-areas.component.html',
    styleUrls: ['../asset-browser-filter.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        AssetBrowserFilterOuterComponent,
        MatFormField,
        MatSelect,
        FormsModule,
        MatOption,
        MatOptgroup,
        TranslatePipe,
    ],
})
export class AssetBrowserFilterAreasComponent implements OnChanges {
    @Input()
    sites: AssetSiteDesc[] = [];

    @Input()
    assets: SpAsset[] = [];

    @Input()
    activeFilters: AssetFilter;

    areas: AssetAreaFilter[] = [];

    areaGroups: { site: AssetSiteDesc; areas: AssetAreaFilter[] }[] = [];

    ngOnChanges(changes: SimpleChanges): void {
        const selectedAreas = this.activeFilters.selectedAreas;
        const allPreviouslySelected =
            !changes.activeFilters &&
            this.areas.length > 0 &&
            this.areas.every(area =>
                selectedAreas?.some(selected => this.compare(area, selected)),
            );
        this.areas = getAssetAreas(this.sites, this.assets);
        this.activeFilters.selectedAreas =
            selectedAreas === undefined || allPreviouslySelected
                ? [...this.areas]
                : this.areas.filter(area =>
                      selectedAreas.some(selected =>
                          this.compare(area, selected),
                      ),
                  );
        this.areaGroups = this.sites
            .map(site => ({
                site,
                areas: this.areas.filter(area => area.siteId === site._id),
            }))
            .filter(group => group.areas.length > 0);
    }

    selectAll(): void {
        this.activeFilters.selectedAreas = [...this.areas];
    }

    selectNone(): void {
        this.activeFilters.selectedAreas = [];
    }

    compare(o1: AssetAreaFilter, o2: AssetAreaFilter): boolean {
        return o1?.siteId === o2?.siteId && o1?.area === o2?.area;
    }
}
