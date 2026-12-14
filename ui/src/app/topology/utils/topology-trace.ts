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
    TopologyDirection,
    TopologyEdge,
} from '@streampipes/platform-services';

export interface Lineage {
    nodes: Set<string>;
    edges: Set<string>;
}

export function edgeKey(edge: TopologyEdge): string {
    return `${edge.source}->${edge.target}`;
}

/** Edges by source and by target, built once per graph for repeated traces. */
export interface EdgeIndex {
    outgoing: Map<string, TopologyEdge[]>;
    incoming: Map<string, TopologyEdge[]>;
}

export function indexEdges(edges: TopologyEdge[]): EdgeIndex {
    const index: EdgeIndex = { outgoing: new Map(), incoming: new Map() };
    edges.forEach(edge => {
        append(index.outgoing, edge.source, edge);
        append(index.incoming, edge.target, edge);
    });
    return index;
}

/**
 * Nodes and edges on paths from the focus node, upstream, downstream or both,
 * up to the given number of hops (0 for unlimited). Each direction visits
 * every reachable node and edge once.
 */
export function traceLineage(
    index: EdgeIndex,
    focus: string,
    direction: TopologyDirection,
    depth: number,
): Lineage {
    const lineage: Lineage = { nodes: new Set([focus]), edges: new Set() };
    if (direction !== 'up') {
        collect(index.outgoing, focus, depth, true, lineage);
    }
    if (direction !== 'down') {
        collect(index.incoming, focus, depth, false, lineage);
    }
    return lineage;
}

function collect(
    adjacent: Map<string, TopologyEdge[]>,
    focus: string,
    depth: number,
    downstream: boolean,
    lineage: Lineage,
): void {
    const distance = new Map<string, number>([[focus, 0]]);
    const queue = [focus];
    // A read position instead of shift(), which copies the array each time.
    for (let head = 0; head < queue.length; head++) {
        const current = queue[head];
        const currentDistance = distance.get(current);
        if (depth > 0 && currentDistance >= depth) {
            continue;
        }
        (adjacent.get(current) ?? []).forEach(edge => {
            const next = downstream ? edge.target : edge.source;
            if (!distance.has(next)) {
                distance.set(next, currentDistance + 1);
                queue.push(next);
            }
            if (distance.get(next) === currentDistance + 1) {
                lineage.edges.add(edgeKey(edge));
            }
        });
    }
    distance.forEach((_, id) => lineage.nodes.add(id));
}

function append(
    map: Map<string, TopologyEdge[]>,
    key: string,
    edge: TopologyEdge,
): void {
    const list = map.get(key);
    if (list) {
        list.push(edge);
    } else {
        map.set(key, [edge]);
    }
}
