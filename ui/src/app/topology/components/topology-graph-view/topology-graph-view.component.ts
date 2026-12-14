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
    computed,
    DestroyRef,
    effect,
    HostListener,
    inject,
    input,
    OnInit,
    signal,
    untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { MatButton } from '@angular/material/button';
import { MatFormField, MatPrefix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatOption, MatSelect } from '@angular/material/select';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    AssetManagementService,
    SpAsset,
    SpAssetModel,
    TopologyDirection,
    TopologyFindings,
    TopologyGraph,
    TopologyService,
} from '@streampipes/platform-services';
import {
    DialogService,
    PanelType,
    SpAlertBannerComponent,
    SpSecondaryToolbarComponent,
} from '@streampipes/shared-ui';
import { TopologyGraphComponent } from '../topology-graph/topology-graph.component';
import { TopologyDetailsComponent } from '../topology-details/topology-details.component';
import {
    TopologyImpactDialogComponent,
    TopologyImpactDialogResult,
} from '../topology-impact-dialog/topology-impact-dialog.component';
import { indexEdges, traceLineage } from '../../utils/topology-trace';

interface AssetOption {
    id: string;
    label: string;
}

@Component({
    selector: 'sp-topology-graph-view',
    templateUrl: './topology-graph-view.component.html',
    styleUrls: ['./topology-graph-view.component.scss'],
    imports: [
        FormsModule,
        MatButton,
        MatFormField,
        MatPrefix,
        MatIcon,
        MatInput,
        MatSelect,
        MatOption,
        MatProgressBar,
        TranslatePipe,
        SpAlertBannerComponent,
        SpSecondaryToolbarComponent,
        TopologyGraphComponent,
        TopologyDetailsComponent,
    ],
})
/**
 * Graph tab of the topology page: toolbar, layered graph, side panel and the
 * impact slide-in.
 */
export class TopologyGraphViewComponent implements OnInit {
    /** Incremented by the page to reload, e.g. after refreshing endpoints. */
    readonly refresh = input(0);

    private topologyService = inject(TopologyService);
    private assetService = inject(AssetManagementService);
    private translate = inject(TranslateService);
    private dialogService = inject(DialogService);
    private destroyRef = inject(DestroyRef);
    private route = inject(ActivatedRoute);

    protected readonly graph = signal<TopologyGraph | null>(null);
    protected readonly findings = signal<TopologyFindings | null>(null);
    protected readonly loading = signal(false);
    protected readonly failed = signal(false);
    protected readonly assetOptions = signal<AssetOption[]>([]);

    protected readonly selectedId = signal<string | null>(null);
    protected readonly search = signal('');
    protected readonly direction = signal<TopologyDirection>('both');
    protected readonly depth = signal(0);
    protected readonly assetId = signal<string | null>(null);

    private impactOpen = false;
    private loadSubscription?: Subscription;
    private findingsSubscription?: Subscription;

    /** Built once per loaded graph, so each selection only walks its own lineage. */
    private readonly edgeIndex = computed(() =>
        indexEdges(this.graph()?.edges ?? []),
    );

    protected readonly lineage = computed(() => {
        const graph = this.graph();
        const selected = this.selectedId();
        return graph && selected
            ? traceLineage(
                  this.edgeIndex(),
                  selected,
                  this.direction(),
                  this.depth(),
              )
            : null;
    });

    protected readonly matches = computed(() => {
        const graph = this.graph();
        const term = this.search().trim().toLowerCase();
        if (!graph || !term) {
            return null;
        }
        return new Set(
            graph.nodes
                .filter(node =>
                    [node.label, ...Object.values(node.attributes ?? {})]
                        .filter(value => !!value)
                        .some(value => value.toLowerCase().includes(term)),
                )
                .map(node => node.id),
        );
    });

    constructor() {
        // Opening the page and reloading show the current state; filter
        // changes may use the server's short-lived snapshot.
        effect(() => {
            this.refresh();
            untracked(() => this.load(true));
        });
    }

    ngOnInit(): void {
        // Other tabs link here with ?node=<topology node id>.
        const node = this.route.snapshot.queryParamMap.get('node');
        if (node) {
            this.selectedId.set(node);
        }
        this.assetService
            .getAllAssets()
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe(assets => this.assetOptions.set(this.toOptions(assets)));
    }

    @HostListener('document:keydown.escape')
    protected clearSelection(): void {
        // Escape closes an open slide-in first; keep the selection then.
        if (!this.impactOpen && !this.dialogService.hasOpenDialogs) {
            this.selectedId.set(null);
        }
    }

    protected load(fresh = false): void {
        this.loading.set(true);
        this.failed.set(false);
        // A newer load wins: otherwise a slow response for the previous asset
        // filter could arrive last and replace the graph.
        this.loadSubscription?.unsubscribe();
        this.loadSubscription = this.topologyService
            .getGraph({ asset: this.assetId() ?? undefined, fresh })
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: graph => {
                    this.graph.set(graph);
                    if (
                        this.selectedId() &&
                        !graph.nodes.some(node => node.id === this.selectedId())
                    ) {
                        this.selectedId.set(null);
                    }
                    this.loading.set(false);
                    this.loadFindings();
                },
                error: () => {
                    this.failed.set(true);
                    this.loading.set(false);
                },
            });
    }

    /**
     * Loads the findings once the graph shows. They come from the snapshot
     * the graph request has just used or built; without them, the graph
     * still works.
     */
    private loadFindings(): void {
        this.findingsSubscription?.unsubscribe();
        this.findingsSubscription = this.topologyService
            .getFindings()
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: findings => this.findings.set(findings),
                error: () => this.findings.set(null),
            });
    }

    protected selectNode(id: string | null): void {
        this.selectedId.set(id);
    }

    protected showImpact(graph: TopologyGraph): void {
        const nodeId = this.selectedId();
        if (!nodeId) {
            return;
        }
        this.impactOpen = true;
        this.dialogService
            .open(TopologyImpactDialogComponent, {
                panelType: PanelType.SLIDE_IN_PANEL,
                title: this.translate.instant('Impact list'),
                // Wide enough for resource, type and path side by side without
                // horizontal scrolling.
                width: '80vw',
                data: { graph, nodeId },
            })
            .afterClosed()
            .subscribe((result?: TopologyImpactDialogResult) => {
                // The overlay closes on Escape before the page sees the same
                // keydown, so reset after the current event.
                setTimeout(() => (this.impactOpen = false));
                if (result?.selectNodeId) {
                    this.selectedId.set(result.selectNodeId);
                }
            });
    }

    protected changeAsset(assetId: string | null): void {
        this.assetId.set(assetId);
        this.load();
    }

    protected reset(): void {
        this.search.set('');
        this.direction.set('both');
        this.depth.set(0);
        this.selectedId.set(null);
        if (this.assetId() !== null) {
            this.assetId.set(null);
            this.load();
        }
    }

    private toOptions(assets: SpAssetModel[]): AssetOption[] {
        const options: AssetOption[] = [];
        const walk = (asset: SpAsset, id: string, prefix: string) => {
            options.push({ id, label: prefix + asset.assetName });
            (asset.assets ?? []).forEach(child =>
                walk(child, child.assetId, prefix + asset.assetName + ' › '),
            );
        };
        assets.forEach(asset => walk(asset, asset.elementId, ''));
        return options;
    }
}
