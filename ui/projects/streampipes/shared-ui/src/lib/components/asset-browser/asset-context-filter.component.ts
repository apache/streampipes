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
    ElementRef,
    TemplateRef,
    viewChild,
    Component,
    ChangeDetectionStrategy,
    inject,
    input,
    output,
    computed,
    OnInit,
    effect,
    untracked,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { CdkConnectedOverlay } from '@angular/cdk/overlay';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe, _ } from '@ngx-translate/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { SpTableColumnFilterService } from '../sp-table/sp-column-filter/sp-table-column-filter.service';
import { SpTableColumnFilterPanelComponent } from '../sp-table/sp-column-filter/sp-table-column-filter-panel.component';
import { sanitizeColumnFilter } from '../sp-table/sp-column-filter/sp-table-column-filter.util';
import { LocalStorageService } from '../../services/local-storage-settings.service';
import { CurrentUserService } from '../../services/current-user.service';
import { SpAssetBrowserService } from './asset-browser.service';
import { AssetCatalog } from './asset-context-index';
import { AssetFilterChipsComponent } from './asset-filter-chips.component';

/** A local filter for views of asset models outside sp-table. */
@Component({
    selector: 'sp-asset-context-filter',
    imports: [
        CdkConnectedOverlay,
        NgTemplateOutlet,
        MatButton,
        MatIcon,
        TranslatePipe,
        AssetFilterChipsComponent,
        SpTableColumnFilterPanelComponent,
    ],
    providers: [SpTableColumnFilterService],
    styleUrl: './asset-context-filter.component.scss',
    templateUrl: './asset-context-filter.component.html',
    changeDetection: ChangeDetectionStrategy.OnPush,
    host: { class: 'flex-row items-center flex-wrap gap-xs' },
})
export class SpAssetContextFilterComponent<
    T extends { assetId?: string },
> implements OnInit {
    /** Let a parent render the active filters below its toolbar. */
    readonly externalChips = input(false);
    readonly filterBar = viewChild<TemplateRef<unknown>>('filterBar');
    readonly rows = input.required<T[]>();
    readonly viewId = input.required<string>();
    /** Optional table filters affect counts, while the table still receives the full context result. */
    readonly countFilter = input<(row: T) => boolean>(() => true);
    readonly filtered = output<T[]>();
    readonly browser = inject(SpAssetBrowserService);
    readonly service: SpTableColumnFilterService<T> = inject(
        SpTableColumnFilterService,
    );
    readonly resultCount = computed(() => this.service.resultCount());
    private readonly host = inject(ElementRef<HTMLElement>);
    private readonly catalog = inject(AssetCatalog);
    private readonly data = toSignal(this.browser.assetData$);
    private readonly storage = inject(LocalStorageService);
    private readonly user = inject(CurrentUserService);
    // Only read the previous per-view key for migration.
    private readonly key = computed(
        () =>
            'asset-context-' +
            this.viewId() +
            '-' +
            this.user.getCurrentUser()?.username,
    );
    private readonly visible = computed(
        () => this.rows()?.filter(row => this.service.matches(row)) ?? [],
    );
    constructor() {
        this.service.connect(
            () => this.rows() ?? [],
            row => this.countFilter()(row),
            () => this.visible().filter(this.countFilter()).length,
        );
        effect(() => {
            const data = this.data();
            untracked(() => {
                this.service.index.set(this.catalog.index(data));
                this.service.reconcile();
            });
        });
        effect(() => {
            const rows = this.visible();
            untracked(() => this.filtered.emit(rows));
        });
    }
    ngOnInit() {
        const config = {
            columnId: 'assetContext',
            label: _('Asset Context'),
            type: 'assetContext' as const,
            value: (row: T) => row.assetId,
            options: () => [],
        };
        this.service.configs.set([config]);
        const saved = sanitizeColumnFilter(
            config,
            this.storage.get(this.key(), null),
        );
        this.service.restore(saved ? { assetContext: saved } : {});
    }
    close() {
        const origin = this.service.openFilter()?.origin;
        if (!origin) {
            return;
        }
        this.service.close();
        const trigger = origin.isConnected
            ? origin
            : this.host.nativeElement.querySelector('button');
        trigger?.focus();
    }
}
