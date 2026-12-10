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
import { NgTemplateOutlet } from '@angular/common';
import { MatIconButton } from '@angular/material/button';
import { MatFormField } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatOption, MatSelect } from '@angular/material/select';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe } from '@ngx-translate/core';
import {
    TopologyFindingRuleDescription,
    TopologyFindingSeverity,
    TopologyNode,
    TopologyService,
} from '@streampipes/platform-services';
import {
    SpAlertBannerComponent,
    SpSecondaryToolbarComponent,
    SpStatusLabelComponent,
    SpTableComponent,
} from '@streampipes/shared-ui';
import { Subscription } from 'rxjs';
import { TopologyLabelsService } from '../../services/topology-labels.service';
import { TopologyNavigationService } from '../../services/topology-navigation.service';
import { TopologyTypes } from '../../services/topology-types';
import {
    buildFindingRows,
    countBySeverity,
    filterFindingRows,
    FindingRow,
    ruleOptions,
    SEVERITIES,
} from '../../utils/topology-findings';

const ALL = 'all';

/**
 * Findings tab: what the finding rules report about the topology, most
 * severe first, filterable by severity and rule.
 */
@Component({
    selector: 'sp-topology-findings',
    templateUrl: './topology-findings.component.html',
    styleUrls: ['./topology-findings.component.scss'],
    imports: [
        NgTemplateOutlet,
        MatIconButton,
        MatFormField,
        MatIcon,
        MatProgressBar,
        MatSelect,
        MatOption,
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
export class TopologyFindingsComponent {
    /** Incremented by the page to reload. */
    readonly refresh = input(0);

    protected labels = inject(TopologyLabelsService);
    private topologyService = inject(TopologyService);
    private navigation = inject(TopologyNavigationService);
    private destroyRef = inject(DestroyRef);

    protected readonly severities = SEVERITIES;
    protected readonly displayedColumns = ['finding', 'resource', 'actions'];

    protected readonly loading = signal(false);
    protected readonly failed = signal(false);
    protected readonly types = signal<TopologyTypes>(this.labels.forTypes([]));
    private readonly rules = signal<TopologyFindingRuleDescription[]>([]);
    private readonly rows = signal<FindingRow[]>([]);
    /** Names of the rules that could not be checked; their findings are missing. */
    protected readonly failedRules = signal<string[]>([]);

    /** The select shows "all" as an option; null would leave it empty. */
    protected readonly all = ALL;
    protected readonly severity = signal<TopologyFindingSeverity | typeof ALL>(
        ALL,
    );
    protected readonly rule = signal<string>(ALL);

    protected readonly counts = computed(() => countBySeverity(this.rows()));
    /** The checked rules with their translated names, sorted by name. */
    protected readonly ruleOptions = computed(() =>
        ruleOptions(this.rules(), this.rows())
            .map(option => ({
                ...option,
                label: this.labels.ruleLabel(option.rule.id, option.rule),
            }))
            .sort((a, b) => a.label.localeCompare(b.label)),
    );
    protected readonly filteredRows = computed(() => {
        const severity = this.severity();
        const rule = this.rule();
        return filterFindingRows(this.rows(), {
            severity: severity === ALL ? null : severity,
            rule: rule === ALL ? null : rule,
        });
    });
    protected readonly hasFindings = computed(() => this.rows().length > 0);

    protected readonly dataSource = new MatTableDataSource<FindingRow>([]);
    private loadSubscription?: Subscription;

    constructor() {
        // Like the graph, opening and reloading check the stored resources:
        // starting or stopping a resource does not refresh the server's
        // snapshot, and findings are mostly about exactly that.
        effect(() => {
            this.refresh();
            untracked(() => this.load());
        });
        effect(() => {
            this.dataSource.data = this.filteredRows();
        });
    }

    protected showInGraph(nodeId: string): void {
        this.navigation.showInGraph(nodeId);
    }

    protected open(node: TopologyNode): void {
        this.navigation.open(node, this.types());
    }

    private load(): void {
        this.loading.set(true);
        this.failed.set(false);
        // A newer load wins, so a slow earlier response cannot replace it.
        this.loadSubscription?.unsubscribe();
        // The response names every node of its findings, so the tab needs no
        // graph request and is not limited by the graph's node cap.
        this.loadSubscription = this.topologyService
            .getFindings(true)
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: result => {
                    this.types.set(this.labels.forTypes(result.nodeTypes));
                    this.rules.set(result.rules ?? []);
                    this.rows.set(buildFindingRows(result));
                    const rules = new Map(
                        (result.rules ?? []).map(rule => [rule.id, rule]),
                    );
                    this.failedRules.set(
                        (result.failedRules ?? []).map(id =>
                            this.labels.ruleLabel(id, rules.get(id)),
                        ),
                    );
                    if (
                        this.rule() !== ALL &&
                        !this.rules().some(rule => rule.id === this.rule())
                    ) {
                        this.rule.set(ALL);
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
