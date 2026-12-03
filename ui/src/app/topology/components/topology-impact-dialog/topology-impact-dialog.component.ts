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

import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { MatButton, MatIconButton } from '@angular/material/button';
import {
    MatButtonToggle,
    MatButtonToggleGroup,
} from '@angular/material/button-toggle';
import { MatDivider } from '@angular/material/divider';
import { MatIcon } from '@angular/material/icon';
import { MatProgressBar } from '@angular/material/progress-bar';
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
    ImpactItem,
    TopologyGraph,
    TopologyNode,
    TopologyService,
} from '@streampipes/platform-services';
import {
    DialogRef,
    SpStatusLabelComponent,
    SpTableComponent,
} from '@streampipes/shared-ui';
import { catchError, of, switchMap, tap } from 'rxjs';
import { TopologyLabelsService } from '../../services/topology-labels.service';
import {
    TopologyTypeCount,
    TopologyTypes,
} from '../../services/topology-types';

export interface TopologyImpactDialogResult {
    /** Node to select in the graph after the panel closes. */
    selectNodeId?: string;
}

/**
 * Slide-in panel listing everything downstream (or upstream) of one
 * resource. Opened through the DialogService, which sets graph and nodeId.
 */
@Component({
    selector: 'sp-topology-impact-dialog',
    templateUrl: './topology-impact-dialog.component.html',
    styleUrls: ['./topology-impact-dialog.component.scss'],
    imports: [
        MatButton,
        MatIconButton,
        MatButtonToggleGroup,
        MatButtonToggle,
        MatDivider,
        MatIcon,
        MatProgressBar,
        MatTooltip,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatCellDef,
        MatCell,
        SpTableComponent,
        SpStatusLabelComponent,
        TranslatePipe,
    ],
})
export class TopologyImpactDialogComponent implements OnInit {
    graph: TopologyGraph;
    nodeId: string;

    protected labels = inject(TopologyLabelsService);
    private topologyService = inject(TopologyService);
    private dialogRef = inject(DialogRef<TopologyImpactDialogComponent>);
    private router = inject(Router);
    private destroyRef = inject(DestroyRef);

    protected readonly direction = signal<'down' | 'up'>('down');
    protected readonly loading = signal(true);
    protected readonly failed = signal(false);
    protected readonly summary = signal<TopologyTypeCount[]>([]);
    protected readonly dataSource = new MatTableDataSource<ImpactItem>([]);
    protected readonly displayedColumns = [
        'resource',
        'type',
        'depth',
        'status',
        'path',
        'actions',
    ];

    protected origin: TopologyNode | undefined;
    private nodesById = new Map<string, TopologyNode>();
    protected types: TopologyTypes;

    private readonly direction$ = toObservable(this.direction);

    ngOnInit(): void {
        this.nodesById = new Map(this.graph.nodes.map(node => [node.id, node]));
        this.types = this.labels.forTypes(this.graph.nodeTypes);
        this.origin = this.nodesById.get(this.nodeId);

        this.direction$
            .pipe(
                tap(() => {
                    this.loading.set(true);
                    this.failed.set(false);
                }),
                switchMap(direction =>
                    this.topologyService.getImpact(this.nodeId, direction).pipe(
                        catchError(() => {
                            this.failed.set(true);
                            return of([] as ImpactItem[]);
                        }),
                    ),
                ),
                takeUntilDestroyed(this.destroyRef),
            )
            .subscribe(items => {
                this.dataSource.data = items;
                this.summary.set(
                    this.types.counts(items.map(item => item.node)),
                );
                this.loading.set(false);
            });
    }

    protected pathLabel(item: ImpactItem): string {
        return item.path
            .map(id => this.nodesById.get(id)?.label ?? id)
            .join(' → ');
    }

    protected showInGraph(node: TopologyNode): void {
        this.dialogRef.close({
            selectNodeId: node.id,
        } satisfies TopologyImpactDialogResult);
    }

    protected open(node: TopologyNode): void {
        const route = this.types.route(node);
        this.dialogRef.close();
        if (route) {
            void this.router.navigate(route.commands, {
                queryParams: route.queryParams,
            });
        }
    }

    protected close(): void {
        this.dialogRef.close();
    }
}
