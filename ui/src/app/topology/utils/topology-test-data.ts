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
    TopologyNode,
    TopologyNodeType,
} from '@streampipes/platform-services';

export const TYPES: TopologyNodeType[] = [
    nodeType('inbound-endpoint', 'SOURCE'),
    nodeType('adapter', 'INGEST'),
    nodeType('pipeline', 'PROCESS'),
    nodeType('dataset', 'STORE'),
    nodeType('chart', 'CONSUME'),
    nodeType('dashboard', 'PRESENT'),
];

export function node(id: string, type: string, label = id): TopologyNode {
    return {
        id,
        type,
        label,
        elementId: type === 'inbound-endpoint' ? null : id,
        status: 'NONE',
        assetIds: [],
        attributes: {},
    } as TopologyNode;
}

export function edge(source: string, target: string): TopologyEdge {
    return {
        source,
        target,
        relation: 'flows',
        attributes: [],
    } as TopologyEdge;
}

export function graph(
    nodes: TopologyNode[],
    edges: TopologyEdge[],
): TopologyGraph {
    return {
        nodeTypes: TYPES,
        nodes,
        edges,
        truncated: false,
    } as TopologyGraph;
}

function nodeType(
    id: string,
    layer: TopologyNodeType['layer'],
): TopologyNodeType {
    return {
        id,
        label: id,
        icon: 'circle',
        layer,
        contributedBy: null,
    } as TopologyNodeType;
}
