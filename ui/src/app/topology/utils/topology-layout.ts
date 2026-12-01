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
    TopologyEdge,
    TopologyGraph,
    TopologyLayer,
    TopologyNode,
} from '@streampipes/platform-services';

export const LAYER_ORDER: TopologyLayer[] = [
    'SOURCE',
    'INGEST',
    'PROCESS',
    'STORE',
    'CONSUME',
    'PRESENT',
];

export const NODE_WIDTH = 200;
export const NODE_HEIGHT = 56;
export const COLUMN_GAP = 48;
export const ROW_GAP = 16;
export const HEADER_HEIGHT = 32;
export const PADDING = 16;

export const MIN_SCALE = 0.4;
export const MAX_SCALE = 1.5;
/** Fitting never shrinks below this, so labels stay readable. */
export const MIN_FIT_SCALE = 0.6;

const ORDERING_SWEEPS = 4;

export interface PositionedNode {
    node: TopologyNode;
    column: number;
    x: number;
    y: number;
}

export interface LayoutColumn {
    layer: TopologyLayer;
    x: number;
    count: number;
}

export interface TopologyLayout {
    nodes: PositionedNode[];
    positions: Map<string, PositionedNode>;
    columns: LayoutColumn[];
    width: number;
    height: number;
}

/**
 * Places nodes in one column per layer, so columns stay stable when the
 * landscape grows, and orders each column by the average position of its
 * neighbours to reduce crossings. Layers without nodes get no column.
 */
export function layoutTopology(graph: TopologyGraph): TopologyLayout {
    const layerByType = new Map(
        graph.nodeTypes.map(type => [type.id, type.layer]),
    );
    const layerOf = (node: TopologyNode): number => {
        const index = LAYER_ORDER.indexOf(layerByType.get(node.type));
        return index >= 0 ? index : LAYER_ORDER.length - 1;
    };

    const usedLayers = [
        ...new Set(graph.nodes.map(node => layerOf(node))),
    ].sort((a, b) => a - b);
    const columnByLayer = new Map(usedLayers.map((layer, i) => [layer, i]));

    const columns: TopologyNode[][] = usedLayers.map(() => []);
    graph.nodes.forEach(node =>
        columns[columnByLayer.get(layerOf(node))].push(node),
    );
    columns.forEach(column =>
        column.sort((a, b) => (a.label ?? '').localeCompare(b.label ?? '')),
    );

    orderColumns(columns, graph.edges);

    const positioned: PositionedNode[] = [];
    columns.forEach((column, columnIndex) =>
        column.forEach((node, rowIndex) =>
            positioned.push({
                node,
                column: columnIndex,
                x: PADDING + columnIndex * (NODE_WIDTH + COLUMN_GAP),
                y: HEADER_HEIGHT + PADDING + rowIndex * (NODE_HEIGHT + ROW_GAP),
            }),
        ),
    );

    const maxRows = Math.max(0, ...columns.map(column => column.length));
    return {
        nodes: positioned,
        positions: new Map(positioned.map(p => [p.node.id, p])),
        columns: usedLayers.map((layer, i) => ({
            layer: LAYER_ORDER[Math.min(layer, LAYER_ORDER.length - 1)],
            x: PADDING + i * (NODE_WIDTH + COLUMN_GAP),
            count: columns[i].length,
        })),
        width:
            PADDING * 2 +
            Math.max(
                0,
                usedLayers.length * (NODE_WIDTH + COLUMN_GAP) - COLUMN_GAP,
            ),
        height:
            HEADER_HEIGHT +
            PADDING * 2 +
            Math.max(0, maxRows * (NODE_HEIGHT + ROW_GAP) - ROW_GAP),
    };
}

export function clampScale(scale: number): number {
    return Math.min(MAX_SCALE, Math.max(MIN_SCALE, scale));
}

/**
 * Largest scale up to 100 % at which the whole layout fits the viewport,
 * but not smaller than MIN_FIT_SCALE; larger graphs scroll.
 */
export function fitScale(
    layout: Pick<TopologyLayout, 'width' | 'height'>,
    viewportWidth: number,
    viewportHeight: number,
): number {
    if (!viewportWidth || !viewportHeight || !layout.width || !layout.height) {
        return 1;
    }
    const scale = Math.min(
        viewportWidth / layout.width,
        viewportHeight / layout.height,
        1,
    );
    return Math.max(MIN_FIT_SCALE, scale);
}

/**
 * Cubic curve from the right edge of the source to the left edge of the target.
 */
export function edgePath(
    source: PositionedNode,
    target: PositionedNode,
): string {
    const x1 = source.x + NODE_WIDTH;
    const y1 = source.y + NODE_HEIGHT / 2;
    const x2 = target.x;
    const y2 = target.y + NODE_HEIGHT / 2;
    const dx = Math.max(COLUMN_GAP / 2, Math.abs(x2 - x1) / 2);
    return `M ${x1} ${y1} C ${x1 + dx} ${y1}, ${x2 - dx} ${y2}, ${x2} ${y2}`;
}

function orderColumns(columns: TopologyNode[][], edges: TopologyEdge[]): void {
    const predecessors = new Map<string, string[]>();
    const successors = new Map<string, string[]>();
    edges.forEach(edge => {
        push(predecessors, edge.target, edge.source);
        push(successors, edge.source, edge.target);
    });

    for (let sweep = 0; sweep < ORDERING_SWEEPS; sweep++) {
        const downward = sweep % 2 === 0;
        const indices = indexMap(columns);
        const order = downward
            ? columns.map((_, i) => i)
            : columns.map((_, i) => columns.length - 1 - i);
        order.forEach(columnIndex => {
            const column = columns[columnIndex];
            const neighbours = downward ? predecessors : successors;
            const weights = new Map(
                column.map((node, rowIndex) => [
                    node.id,
                    barycenter(neighbours.get(node.id), indices) ?? rowIndex,
                ]),
            );
            column.sort((a, b) => weights.get(a.id) - weights.get(b.id));
            column.forEach((node, rowIndex) => indices.set(node.id, rowIndex));
        });
    }
}

function barycenter(
    neighbours: string[] | undefined,
    indices: Map<string, number>,
): number | undefined {
    const positions = (neighbours ?? [])
        .map(id => indices.get(id))
        .filter(index => index !== undefined);
    return positions.length
        ? positions.reduce((sum, index) => sum + index, 0) / positions.length
        : undefined;
}

function indexMap(columns: TopologyNode[][]): Map<string, number> {
    const indices = new Map<string, number>();
    columns.forEach(column =>
        column.forEach((node, rowIndex) => indices.set(node.id, rowIndex)),
    );
    return indices;
}

function push(map: Map<string, string[]>, key: string, value: string): void {
    const list = map.get(key);
    if (list) {
        list.push(value);
    } else {
        map.set(key, [value]);
    }
}
