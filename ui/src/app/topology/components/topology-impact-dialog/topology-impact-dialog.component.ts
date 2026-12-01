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
    TopologyNodeType,
    TopologyService,
} from '@streampipes/platform-services';
import {
    DialogRef,
    SpStatusLabelComponent,
    SpTableComponent,
} from '@streampipes/shared-ui';
import { catchError, of, switchMap, tap } from 'rxjs';
import {
    TopologyDetailLink,
    TopologyLabelsService,
} from '../../services/topology-labels.service';

export interface TopologyImpactDialogResult {
    /** Node to select in the graph after the panel closes. */
    selectNodeId?: string;
}

interface TypeSummary {
    typeId: string;
    label: string;
    icon: string;
    count: number;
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
    protected readonly summary = signal<TypeSummary[]>([]);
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
    private typesById = new Map<string, TopologyNodeType>();

    private readonly direction$ = toObservable(this.direction);

    ngOnInit(): void {
        this.nodesById = new Map(this.graph.nodes.map(node => [node.id, node]));
        this.typesById = new Map(
            this.graph.nodeTypes.map(type => [type.id, type]),
        );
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
                this.summary.set(this.summarize(items));
                this.loading.set(false);
            });
    }

    protected typeLabel(node: TopologyNode): string {
        return this.labels.typeLabel(node.type, this.typesById.get(node.type));
    }

    protected typeIcon(node: TopologyNode): string {
        return this.typesById.get(node.type)?.icon ?? 'circle';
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

    protected detailRoute(node: TopologyNode): TopologyDetailLink | undefined {
        return this.labels.detailRoute(node, this.typesById.get(node.type));
    }

    protected open(node: TopologyNode): void {
        const route = this.detailRoute(node);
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

    private summarize(items: ImpactItem[]): TypeSummary[] {
        const counts = new Map<string, number>();
        items.forEach(item =>
            counts.set(item.node.type, (counts.get(item.node.type) ?? 0) + 1),
        );
        return this.graph.nodeTypes
            .filter(type => counts.has(type.id))
            .map(type => ({
                typeId: type.id,
                label: this.labels.typeLabel(type.id, type),
                icon: type.icon,
                count: counts.get(type.id),
            }));
    }
}
