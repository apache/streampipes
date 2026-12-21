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

    private readonly filterService = inject(SpTableColumnFilterService);
    private readonly button = viewChild('filterButton', {
        read: ElementRef<HTMLButtonElement>,
    });

    readonly config = computed(() =>
        this.filterService
            .configs()
            .find(config => config.columnId === this.columnId()),
    );
    readonly active = computed(() =>
        this.filterService.isActive(this.columnId()),
    );
    readonly open = computed(() => this.filterService.isOpen(this.columnId()));

    /** Opens the filter panel without sorting the column underneath. */
    toggle(event: Event): void {
        event.stopPropagation();
        if (this.open()) {
            this.filterService.close();
            return;
        }
        this.filterService.open(this.columnId(), this.button().nativeElement);
    }
}
