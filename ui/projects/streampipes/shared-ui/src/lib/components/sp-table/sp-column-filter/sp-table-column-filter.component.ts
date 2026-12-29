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
    ChangeDetectionStrategy,
    Component,
    computed,
    ElementRef,
    inject,
    input,
    viewChild,
} from '@angular/core';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe } from '@ngx-translate/core';
import { FACETS, Facet } from '../../asset-browser/asset-context-index';
import type { SpAssetContextFilterComponent } from '../../asset-browser/asset-context-filter.component';
import { SpTableColumnFilterService } from './sp-table-column-filter.service';

/**
 * Filter button for a column header of `sp-table`. It renders nothing when
 * the table has no filter config for the column.
 */
@Component({
    selector: 'sp-table-column-filter',
    templateUrl: './sp-table-column-filter.component.html',
    styleUrls: ['./sp-table-column-filter.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [MatIconButton, MatIcon, MatTooltip, TranslatePipe],
})
export class SpTableColumnFilterComponent {
    readonly columnId = input.required<string>();

    /** Header shortcuts may share a local filter with an adjacent map or grid. */
    readonly assetFilter =
        input<SpAssetContextFilterComponent<{ assetId?: string }>>();
    readonly facet = input<Facet>();
    private readonly table = inject(SpTableColumnFilterService);
    private readonly service = computed(
        () => this.assetFilter()?.service ?? this.table,
    );
    private readonly button = viewChild('filterButton', {
        read: ElementRef<HTMLButtonElement>,
    });

    readonly config = computed(() => {
        const config = this.service().config(this.columnId());
        const facet = FACETS.find(f => f.key === this.facet());
        return config && facet ? { ...config, label: facet.label } : config;
    });
    readonly active = computed(() =>
        this.facet()
            ? !!this.service().selection()[this.facet()]?.length
            : this.service().isActive(this.columnId()),
    );
    readonly open = computed(
        () =>
            this.service().isOpen(this.columnId()) &&
            (!this.facet() ||
                this.service().openFilter()?.facet === this.facet()),
    );

    /** Opens the filter panel without sorting the column underneath. */
    toggle(event: Event): void {
        event.stopPropagation();
        if (this.open()) {
            this.service().close();
            return;
        }
        this.service().open(
            this.columnId(),
            this.button().nativeElement,
            this.facet(),
        );
    }
}
