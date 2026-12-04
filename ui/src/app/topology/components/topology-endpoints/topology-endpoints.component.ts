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
    inject,
    input,
    signal,
    untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { MatIconButton } from '@angular/material/button';
import { MatFormField, MatPrefix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatOptgroup, MatOption, MatSelect } from '@angular/material/select';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    AdapterService,
    EndpointResolutionResult,
    PipelineElementService,
    TopologyNode,
    TopologyService,
} from '@streampipes/platform-services';
import {
    SpAlertBannerComponent,
    SpSecondaryToolbarComponent,
    SpStatusLabelComponent,
    SpTableComponent,
} from '@streampipes/shared-ui';
import { catchError, forkJoin, of, Subscription } from 'rxjs';
import { TopologyLabelsService } from '../../services/topology-labels.service';
import { TopologyTypes } from '../../services/topology-types';
import {
    buildEndpointRows,
    connectorOptions,
    ConnectorOption,
    EndpointGraphIndex,
    EndpointRow,
    indexEndpointGraph,
} from '../../utils/topology-endpoints';

interface AttributeColumn {
    key: string;
    label: string;
}

/**
 * Endpoints tab: the endpoints of one connector type, grouped by endpoint
 * URI, with the columns that connector's resolver reports.
 */
@Component({
    selector: 'sp-topology-endpoints',
    templateUrl: './topology-endpoints.component.html',
    styleUrls: ['./topology-endpoints.component.scss'],
    imports: [
        NgTemplateOutlet,
        DatePipe,
        FormsModule,
        MatIconButton,
        MatFormField,
        MatPrefix,
        MatIcon,
        MatInput,
        MatProgressBar,
        MatSelect,
        MatOption,
        MatOptgroup,
        MatTooltip,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatCellDef,
        MatCell,
        TranslatePipe,
        SpAlertBannerComponent,
        SpSecondaryToolbarComponent,
        SpStatusLabelComponent,
        SpTableComponent,
    ],
})
export class TopologyEndpointsComponent {
    /** Incremented by the page to reload, e.g. after refreshing endpoints. */
    readonly refresh = input(0);

    protected labels = inject(TopologyLabelsService);
    private topologyService = inject(TopologyService);
    private adapterService = inject(AdapterService);
    private pipelineElementService = inject(PipelineElementService);
    private router = inject(Router);
    private translate = inject(TranslateService);
    private destroyRef = inject(DestroyRef);

    protected readonly loading = signal(false);
    protected readonly failed = signal(false);
    private readonly results = signal<EndpointResolutionResult[]>([]);
    private readonly connectorNames = signal(new Map<string, string>());
    private readonly graphIndex = signal<EndpointGraphIndex>({
        resources: new Map(),
        endpoints: new Map(),
    });
    protected readonly types = signal<TopologyTypes>(this.labels.forTypes([]));
    private loadSubscription?: Subscription;

    protected readonly appId = signal<string | null>(null);
    protected readonly search = signal('');

    protected readonly connectors = computed<ConnectorOption[]>(() =>
        connectorOptions(this.results(), this.connectorNames()),
    );

    protected readonly connectorGroups = computed(() =>
        [
            {
                type: 'ADAPTER',
                label: this.translate.instant('Adapters'),
                options: this.connectors().filter(o => o.type === 'ADAPTER'),
            },
            {
                type: 'DATA_SINK',
                label: this.translate.instant('Data sinks'),
                options: this.connectors().filter(o => o.type === 'DATA_SINK'),
            },
        ].filter(group => group.options.length > 0),
    );

    protected readonly rows = computed<EndpointRow[]>(() =>
        buildEndpointRows(
            this.results().filter(result => result.appId === this.appId()),
            this.graphIndex(),
            this.search(),
        ),
    );

    protected readonly attributeColumns = computed<AttributeColumn[]>(() => {
        const columns = new Map<string, AttributeColumn>();
        this.rows().forEach(row =>
            row.attributes.forEach(attribute => {
                if (!columns.has(attribute.key)) {
                    columns.set(attribute.key, {
                        key: attribute.key,
                        label: this.labels.attributeLabel(
                            attribute.key,
                            attribute.label,
                        ),
                    });
                }
            }),
        );
        return [...columns.values()];
    });

    protected readonly displayedColumns = computed(() => [
        'endpoint',
        'resource',
        ...this.attributeColumns().map(column => 'attr:' + column.key),
        'status',
        'resolvedAt',
        'actions',
    ]);

    protected readonly summary = computed(() => {
        const rows = this.rows();
        return {
            endpoints: new Set(rows.filter(row => row.uri).map(row => row.uri))
                .size,
            resources: new Set(rows.map(row => row.resultId)).size,
        };
    });

    protected readonly dataSource = new MatTableDataSource<EndpointRow>([]);

    constructor() {
        effect(() => {
            this.refresh();
            untracked(() => this.load());
        });
        effect(() => {
            this.dataSource.data = this.rows();
        });
    }

    protected changeConnector(appId: string): void {
        this.appId.set(appId);
    }

    protected attributeValue(row: EndpointRow, key: string): string {
        const attribute = row.attributes.find(a => a.key === key);
        return attribute
            ? this.labels.attributeValue(attribute.key, attribute.value)
            : '';
    }

    /** Protocol and type of the endpoint; just the protocol if its node is not in the graph. */
    protected endpointSubtitle(row: EndpointRow): string {
        return row.endpoint
            ? this.types().subtitle(row.endpoint)
            : (row.protocol ?? '');
    }

    protected showInGraph(nodeId: string): void {
        void this.router.navigate(['topology', 'graph'], {
            queryParams: { node: nodeId },
        });
    }

    protected open(node: TopologyNode): void {
        const route = this.types().route(node);
        if (route) {
            void this.router.navigate(route.commands, {
                queryParams: route.queryParams,
            });
        }
    }

    private load(): void {
        this.loading.set(true);
        this.failed.set(false);
        // A newer load wins, so a slow earlier response cannot replace it.
        this.loadSubscription?.unsubscribe();
        this.loadSubscription = forkJoin({
            results: this.topologyService.getEndpointResolutions(),
            graph: this.topologyService.getGraph({ fresh: true }),
            adapters: this.adapterService
                .getAdapterDescriptions()
                .pipe(catchError(() => of([]))),
            sinks: this.pipelineElementService
                .getDataSinks()
                .pipe(catchError(() => of([]))),
        })
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: ({ results, graph, adapters, sinks }) => {
                    this.connectorNames.set(
                        new Map(
                            [...adapters, ...sinks].map(description => [
                                description.appId,
                                description.name,
                            ]),
                        ),
                    );
                    this.types.set(this.labels.forTypes(graph.nodeTypes));
                    this.graphIndex.set(
                        indexEndpointGraph(graph, typeId =>
                            this.labels.isEndpoint(typeId),
                        ),
                    );
                    this.results.set(
                        results.filter(
                            result => result.status !== 'UNSUPPORTED',
                        ),
                    );
                    const options = this.connectors();
                    if (
                        !options.some(option => option.appId === this.appId())
                    ) {
                        this.appId.set(options[0]?.appId ?? null);
                    }
                    this.loading.set(false);
                },
                error: () => {
                    this.failed.set(true);
                    this.loading.set(false);
                },
            });
    }
}
