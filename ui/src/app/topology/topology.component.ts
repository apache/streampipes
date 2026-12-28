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

import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { TopologyService } from '@streampipes/platform-services';
import {
    SpBasicViewComponent,
    SpBreadcrumbService,
    SpNavigationItem,
    SpPageHeaderComponent,
    SpPageNavTabsComponent,
} from '@streampipes/shared-ui';
import { map, timer } from 'rxjs';
import { TopologyEndpointsComponent } from './components/topology-endpoints/topology-endpoints.component';
import { TopologyFindingsComponent } from './components/topology-findings/topology-findings.component';
import { TopologyGraphViewComponent } from './components/topology-graph-view/topology-graph-view.component';

export type TopologyView = 'graph' | 'findings' | 'endpoints';

const VIEWS: TopologyView[] = ['graph', 'findings', 'endpoints'];
const REFRESH_RELOAD_DELAY_MS = 3000;

/**
 * Topology page: header with page-wide actions, one tab per view. The view is
 * the route parameter, as on the settings page.
 */
@Component({
    selector: 'sp-topology',
    templateUrl: './topology.component.html',
    styleUrls: ['./topology.component.scss'],
    imports: [
        MatButton,
        MatIconButton,
        MatIcon,
        MatTooltip,
        TranslatePipe,
        SpBasicViewComponent,
        SpPageHeaderComponent,
        SpPageNavTabsComponent,
        TopologyGraphViewComponent,
        TopologyEndpointsComponent,
        TopologyFindingsComponent,
    ],
})
export class TopologyComponent {
    private topologyService = inject(TopologyService);
    private breadcrumbService = inject(SpBreadcrumbService);
    private translate = inject(TranslateService);
    private snackBar = inject(MatSnackBar);
    private router = inject(Router);
    private destroyRef = inject(DestroyRef);

    protected readonly view = signal<TopologyView>('graph');
    /** Incremented to make the active view reload. */
    protected readonly refreshCount = signal(0);

    protected readonly tabs: SpNavigationItem[] = [
        {
            itemId: 'graph',
            itemIcon: 'account_tree',
            itemTitle: this.translate.instant('Graph'),
            itemLink: ['topology', 'graph'],
        },
        {
            itemId: 'findings',
            itemIcon: 'fact_check',
            itemTitle: this.translate.instant('Findings'),
            itemLink: ['topology', 'findings'],
        },
        {
            itemId: 'endpoints',
            itemIcon: 'dns',
            itemTitle: this.translate.instant('Endpoints'),
            itemLink: ['topology', 'endpoints'],
        },
    ];

    constructor() {
        inject(ActivatedRoute)
            .paramMap.pipe(
                map(params => params.get('view')),
                takeUntilDestroyed(),
            )
            .subscribe(view => {
                if (!VIEWS.includes(view as TopologyView)) {
                    void this.router.navigate(['topology', 'graph'], {
                        replaceUrl: true,
                    });
                    return;
                }
                this.view.set(view as TopologyView);
                this.breadcrumbService.updateBreadcrumb([
                    {
                        label: this.translate.instant('Topology'),
                        link: ['topology'],
                    },
                    {
                        label: this.tabs.find(tab => tab.itemId === view)
                            .itemTitle,
                    },
                ]);
            });
    }

    protected reload(): void {
        this.refreshCount.update(count => count + 1);
    }

    protected refreshEndpoints(): void {
        this.topologyService
            .refreshEndpoints()
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe(() => {
                this.snackBar.open(
                    this.translate.instant(
                        'Resolving endpoints again. The topology reloads in a few seconds.',
                    ),
                    undefined,
                    { duration: REFRESH_RELOAD_DELAY_MS },
                );
                timer(REFRESH_RELOAD_DELAY_MS)
                    .pipe(takeUntilDestroyed(this.destroyRef))
                    .subscribe(() => this.reload());
            });
    }
}
