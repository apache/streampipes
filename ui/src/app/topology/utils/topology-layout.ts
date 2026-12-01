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
export const NODE_HEIGHT = 64;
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
    /** Index of the column the node is drawn in, from left to right. */
    column: number;
    x: number;
    y: number;
}

/** Header of one layer; it spans all columns of the layer. */
export interface LayoutColumn {
    layer: TopologyLayer;
    x: number;
    width: number;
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
 *
 * A layer whose nodes are connected among themselves, e.g. a pipeline that
 * feeds another pipeline, is split into several columns, so that every such
 * edge runs from left to right; the header spans them.
 */
export function layoutTopology(graph: TopologyGraph): TopologyLayout {
    const layerByType = new Map(
        graph.nodeTypes.map(type => [type.id, type.layer]),
    );
    const layerOf = (node: TopologyNode): number => {
        const index = LAYER_ORDER.indexOf(layerByType.get(node.type));
        return index >= 0 ? index : LAYER_ORDER.length - 1;
    };

    const layerById = new Map(
        graph.nodes.map(node => [node.id, layerOf(node)]),
    );
    const rankById = rankWithinLayers(graph.nodes, graph.edges, layerById);

    // One column per layer and rank, ordered by layer, then by rank.
    const keyOf = (node: TopologyNode): string =>
        `${layerById.get(node.id)}:${rankById.get(node.id)}`;
    const placements = new Map<string, { layer: number; rank: number }>();
    graph.nodes.forEach(node =>
        placements.set(keyOf(node), {
            layer: layerById.get(node.id),
            rank: rankById.get(node.id),
        }),
    );
    const columnKeys = [...placements.entries()].sort(
        ([, a], [, b]) => a.layer - b.layer || a.rank - b.rank,
    );
    const columnIndex = new Map(columnKeys.map(([key], i) => [key, i]));

    const columns: TopologyNode[][] = columnKeys.map(() => []);
    graph.nodes.forEach(node =>
        columns[columnIndex.get(keyOf(node))].push(node),
    );
    columns.forEach(column =>
        column.sort((a, b) => (a.label ?? '').localeCompare(b.label ?? '')),
    );

    orderColumns(columns, graph.edges);

    const columnX = (index: number): number =>
        PADDING + index * (NODE_WIDTH + COLUMN_GAP);
    const positioned: PositionedNode[] = [];
    columns.forEach((column, index) =>
        column.forEach((node, rowIndex) =>
            positioned.push({
                node,
                column: index,
                x: columnX(index),
                y: HEADER_HEIGHT + PADDING + rowIndex * (NODE_HEIGHT + ROW_GAP),
            }),
        ),
    );

    const headers: LayoutColumn[] = [];
    columnKeys.forEach(([, { layer }], index) => {
        const previous = headers[headers.length - 1];
        if (previous && previous.layer === layerName(layer)) {
            previous.width += COLUMN_GAP + NODE_WIDTH;
            previous.count += columns[index].length;
        } else {
            headers.push({
                layer: layerName(layer),
                x: columnX(index),
                width: NODE_WIDTH,
                count: columns[index].length,
            });
        }
    });

    const maxRows = Math.max(0, ...columns.map(column => column.length));
    return {
        nodes: positioned,
        positions: new Map(positioned.map(p => [p.node.id, p])),
        columns: headers,
        width:
            PADDING * 2 +
            Math.max(
                0,
                columns.length * (NODE_WIDTH + COLUMN_GAP) - COLUMN_GAP,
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

function layerName(layer: number): TopologyLayer {
    return LAYER_ORDER[Math.min(layer, LAYER_ORDER.length - 1)];
}

/**
 * Longest path of each node along the edges inside its own layer, so that a
 * node is placed to the right of every node of its layer that feeds it.
 * Nodes on a cycle keep the rank they have reached when the cycle is found.
 */
function rankWithinLayers(
    nodes: TopologyNode[],
    edges: TopologyEdge[],
    layerById: Map<string, number>,
): Map<string, number> {
    const rank = new Map(nodes.map(node => [node.id, 0]));
    const inner = edges.filter(
        edge =>
            edge.source !== edge.target &&
            layerById.has(edge.source) &&
            layerById.get(edge.source) === layerById.get(edge.target),
    );
    if (inner.length === 0) {
        return rank;
    }
    const successors = new Map<string, string[]>();
    const indegree = new Map(nodes.map(node => [node.id, 0]));
    inner.forEach(edge => {
        push(successors, edge.source, edge.target);
        indegree.set(edge.target, indegree.get(edge.target) + 1);
    });
    const queue = nodes
        .map(node => node.id)
        .filter(id => indegree.get(id) === 0);
    while (queue.length > 0) {
        const id = queue.shift();
        (successors.get(id) ?? []).forEach(next => {
            rank.set(next, Math.max(rank.get(next), rank.get(id) + 1));
            indegree.set(next, indegree.get(next) - 1);
            if (indegree.get(next) === 0) {
                queue.push(next);
            }
        });
    }
    return rank;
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
