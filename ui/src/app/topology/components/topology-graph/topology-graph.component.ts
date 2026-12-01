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
    afterNextRender,
    Component,
    computed,
    DestroyRef,
    effect,
    ElementRef,
    inject,
    Injector,
    input,
    output,
    signal,
    untracked,
    viewChild,
} from '@angular/core';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { TranslatePipe } from '@ngx-translate/core';
import {
    TopologyEdge,
    TopologyGraph,
    TopologyNode,
} from '@streampipes/platform-services';
import { SpStatusLabelComponent } from '@streampipes/shared-ui';
import { TopologyLabelsService } from '../../services/topology-labels.service';
import {
    clampScale,
    edgePath,
    fitScale,
    layoutTopology,
    MAX_SCALE,
    MIN_SCALE,
    NODE_HEIGHT,
    COLUMN_GAP,
    NODE_WIDTH,
} from '../../utils/topology-layout';
import { edgeKey, Lineage } from '../../utils/topology-trace';

interface RenderedEdge {
    key: string;
    edge: TopologyEdge;
    path: string;
    inactive: boolean;
}

const ZOOM_STEP = 0.1;

@Component({
    selector: 'sp-topology-graph',
    templateUrl: './topology-graph.component.html',
    styleUrls: ['./topology-graph.component.scss'],
    imports: [
        MatIcon,
        MatIconButton,
        MatTooltip,
        SpStatusLabelComponent,
        TranslatePipe,
    ],
})
export class TopologyGraphComponent {
    readonly graph = input.required<TopologyGraph>();
    readonly selectedId = input<string | null>(null);
    readonly lineage = input<Lineage | null>(null);
    readonly matches = input<Set<string> | null>(null);

    readonly nodeSelected = output<string | null>();

    protected labels = inject(TopologyLabelsService);
    private injector = inject(Injector);
    private destroyRef = inject(DestroyRef);

    private readonly canvas = viewChild<ElementRef<HTMLElement>>('canvas');

    protected readonly layout = computed(() => layoutTopology(this.graph()));
    protected readonly scale = signal(1);
    protected readonly minScale = MIN_SCALE;
    protected readonly maxScale = MAX_SCALE;
    protected readonly nodeWidth = NODE_WIDTH;
    /** Space between a lane and the nodes it holds; lanes keep half the column gap apart. */
    protected readonly laneInset = COLUMN_GAP / 4;
    protected readonly nodeHeight = NODE_HEIGHT;
    /** Refit on resize until the user zooms by hand. */
    private readonly autoFit = signal(true);

    private readonly typesById = computed(
        () => new Map(this.graph().nodeTypes.map(type => [type.id, type])),
    );

    private readonly nodesById = computed(
        () => new Map(this.graph().nodes.map(node => [node.id, node])),
    );

    protected readonly edges = computed<RenderedEdge[]>(() => {
        const positions = this.layout().positions;
        return this.graph()
            .edges.filter(
                edge =>
                    positions.has(edge.source) && positions.has(edge.target),
            )
            .map(edge => ({
                key: edgeKey(edge),
                edge,
                path: edgePath(
                    positions.get(edge.source),
                    positions.get(edge.target),
                ),
                inactive: this.isInactive(this.nodesById().get(edge.source)),
            }));
    });

    constructor() {
        afterNextRender(() => {
            // While a node is selected the details panel opens or closes;
            // keep the zoom then so the graph does not jump.
            const observer = new ResizeObserver(() => {
                if (untracked(this.autoFit) && !untracked(this.selectedId)) {
                    this.fit();
                }
            });
            observer.observe(this.canvas()!.nativeElement);
            this.destroyRef.onDestroy(() => observer.disconnect());
        });

        // Every newly loaded graph starts fitted.
        effect(() => {
            this.layout();
            untracked(() => {
                this.autoFit.set(true);
                this.fit();
            });
        });

        effect(() => {
            const id = this.selectedId();
            if (id) {
                afterNextRender(() => this.scrollToNode(id), {
                    injector: this.injector,
                });
            }
        });
    }

    protected nodeLabel(node: TopologyNode): string {
        return this.labels.nodeLabel(node);
    }

    protected nodeSubtitle(node: TopologyNode): string {
        return this.labels.nodeSubtitle(node, this.typesById().get(node.type));
    }

    protected typeIcon(node: TopologyNode): string {
        return this.typesById().get(node.type)?.icon ?? 'circle';
    }

    protected typeLabel(node: TopologyNode): string {
        return this.labels.typeLabel(
            node.type,
            this.typesById().get(node.type),
        );
    }

    protected isNodeDimmed(id: string): boolean {
        const lineage = this.lineage();
        const matches = this.matches();
        return (
            (lineage !== null && !lineage.nodes.has(id)) ||
            (matches !== null && !matches.has(id))
        );
    }

    protected isEdgeHighlighted(key: string): boolean {
        return this.lineage()?.edges.has(key) ?? false;
    }

    protected isEdgeDimmed(rendered: RenderedEdge): boolean {
        const lineage = this.lineage();
        if (lineage !== null) {
            return !lineage.edges.has(rendered.key);
        }
        return (
            this.isNodeDimmed(rendered.edge.source) ||
            this.isNodeDimmed(rendered.edge.target)
        );
    }

    protected select(event: Event, id: string): void {
        event.stopPropagation();
        this.nodeSelected.emit(this.selectedId() === id ? null : id);
    }

    protected clearSelection(): void {
        if (this.selectedId() !== null) {
            this.nodeSelected.emit(null);
        }
    }

    protected zoomBy(step: number): void {
        this.autoFit.set(false);
        this.scale.set(clampScale(Math.round((this.scale() + step) * 10) / 10));
    }

    protected zoomIn(): void {
        this.zoomBy(ZOOM_STEP);
    }

    protected zoomOut(): void {
        this.zoomBy(-ZOOM_STEP);
    }

    protected fitToView(): void {
        this.autoFit.set(true);
        this.fit();
    }

    private fit(): void {
        // Before the first render the resize observer fits instead.
        const element = this.canvas()?.nativeElement;
        if (!element) {
            return;
        }
        this.scale.set(
            fitScale(this.layout(), element.clientWidth, element.clientHeight),
        );
    }

    /** Ctrl or Cmd plus wheel (and trackpad pinch) zooms. */
    protected onWheel(event: WheelEvent): void {
        if (!event.ctrlKey && !event.metaKey) {
            return;
        }
        event.preventDefault();
        this.zoomBy(event.deltaY < 0 ? ZOOM_STEP : -ZOOM_STEP);
    }

    private scrollToNode(id: string): void {
        const element = this.canvas()?.nativeElement.querySelector(
            `[data-node-id="${CSS.escape(id)}"]`,
        );
        const reducedMotion = window.matchMedia(
            '(prefers-reduced-motion: reduce)',
        ).matches;
        element?.scrollIntoView({
            block: 'nearest',
            inline: 'nearest',
            behavior: reducedMotion ? 'auto' : 'smooth',
        });
    }

    private isInactive(node: TopologyNode | undefined): boolean {
        return node?.status === 'STOPPED' || node?.status === 'ERROR';
    }
}
