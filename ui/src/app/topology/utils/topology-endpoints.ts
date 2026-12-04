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
    EndpointAttribute,
    EndpointDirection,
    EndpointResolutionModelType,
    EndpointResolutionResult,
    EndpointResolutionStatus,
    TopologyGraph,
    TopologyNode,
} from '@streampipes/platform-services';

export interface ConnectorOption {
    appId: string;
    name: string;
    type: EndpointResolutionModelType;
    /** Adapters or sinks of this connector with a stored result. */
    resources: number;
    /** Of those, how many could not be resolved. */
    failed: number;
}

export interface EndpointRow {
    resultId: string;
    /** Null when the resolution failed and there is no endpoint. */
    uri: string | null;
    protocol?: string;
    direction?: EndpointDirection;
    /** The endpoint's node in the loaded graph, if it is there. */
    endpoint?: TopologyNode;
    /** First row of its endpoint group; only that row shows the endpoint. */
    groupStart: boolean;
    groupSize: number;
    /** The adapter's or pipeline's node in the loaded graph, if it is there. */
    resource?: TopologyNode;
    resourceLabel: string;
    attributes: EndpointAttribute[];
    status: EndpointResolutionStatus;
    error?: string;
    resolvedAt?: number;
}

/**
 * One option per connector type that has stored results, named after the
 * adapter or sink description, sorted by name.
 */
export function connectorOptions(
    results: EndpointResolutionResult[],
    names: Map<string, string>,
): ConnectorOption[] {
    const options = new Map<string, ConnectorOption>();
    results.forEach(result => {
        const option = options.get(result.appId) ?? {
            appId: result.appId,
            name: names.get(result.appId) ?? fallbackName(result.appId),
            type: result.resourceType,
            resources: 0,
            failed: 0,
        };
        option.resources++;
        if (result.status === 'FAILED') {
            option.failed++;
        }
        options.set(result.appId, option);
    });
    return [...options.values()].sort((a, b) => a.name.localeCompare(b.name));
}

/**
 * Where the resources and endpoints of resolution results are in a loaded
 * graph. Nodes are found through the graph rather than by building their ids,
 * so the rows follow however the backend names its nodes.
 */
export interface EndpointGraphIndex {
    /** Resources by element id (adapter or pipeline id). */
    resources: Map<string, TopologyNode>;
    /** Endpoint nodes by URI and the element id of the resource they connect to. */
    endpoints: Map<string, TopologyNode>;
}

export function indexEndpointGraph(
    graph: TopologyGraph,
    isEndpoint: (typeId: string) => boolean,
): EndpointGraphIndex {
    const nodesById = new Map(graph.nodes.map(node => [node.id, node]));
    const index: EndpointGraphIndex = {
        resources: new Map(),
        endpoints: new Map(),
    };
    // Resources connected to an endpoint come first, so they win if another
    // node happens to share their element id.
    graph.edges.forEach(edge => {
        const source = nodesById.get(edge.source);
        const target = nodesById.get(edge.target);
        if (!source || !target) {
            return;
        }
        const [endpoint, resource] = isEndpoint(source.type)
            ? [source, target]
            : [target, source];
        if (isEndpoint(endpoint.type) && resource.elementId) {
            index.endpoints.set(
                endpointKey(endpoint.label, resource.elementId),
                endpoint,
            );
            index.resources.set(resource.elementId, resource);
        }
    });
    graph.nodes
        .filter(node => node.elementId && !isEndpoint(node.type))
        .forEach(node => {
            if (!index.resources.has(node.elementId)) {
                index.resources.set(node.elementId, node);
            }
        });
    return index;
}

function endpointKey(uri: string, resourceElementId: string): string {
    return `${uri}\n${resourceElementId}`;
}

/**
 * One row per endpoint and resource, sorted and grouped by endpoint URI.
 * Failed resolutions get a row without endpoint at the end.
 */
export function buildEndpointRows(
    results: EndpointResolutionResult[],
    graph: EndpointGraphIndex,
    search = '',
): EndpointRow[] {
    const rows: EndpointRow[] = [];
    results.forEach(result => {
        const resource = graph.resources.get(result.resourceId);
        const base = {
            resultId: result.elementId,
            resource,
            resourceLabel: resource?.label ?? result.resourceId,
            status: result.status,
            error: result.error ?? undefined,
            resolvedAt: result.resolvedAt ?? undefined,
            groupStart: false,
            groupSize: 1,
        };
        const endpoints = result.endpoints ?? [];
        if (endpoints.length === 0) {
            rows.push({ ...base, uri: null, attributes: [] });
        }
        endpoints.forEach(endpoint =>
            rows.push({
                ...base,
                uri: endpoint.uri,
                protocol: endpoint.protocol,
                direction: endpoint.direction,
                endpoint: graph.endpoints.get(
                    endpointKey(endpoint.uri, result.resourceId),
                ),
                attributes: endpoint.attributes ?? [],
            }),
        );
    });

    const term = search.trim().toLowerCase();
    const filtered = term
        ? rows.filter(row =>
              [
                  row.uri,
                  row.resourceLabel,
                  ...row.attributes.map(attribute => attribute.value),
              ].some(value => value?.toLowerCase().includes(term)),
          )
        : rows;

    filtered.sort(
        (a, b) =>
            compareUri(a.uri, b.uri) ||
            a.resourceLabel.localeCompare(b.resourceLabel),
    );
    filtered.forEach((row, index) => {
        const previous = filtered[index - 1];
        row.groupStart = !previous || previous.uri !== row.uri;
        row.groupSize = row.groupStart
            ? filtered.filter(other => other.uri === row.uri).length
            : 0;
    });
    return filtered;
}

function compareUri(a: string | null, b: string | null): number {
    if (a === b) {
        return 0;
    }
    if (a === null) {
        return 1;
    }
    if (b === null) {
        return -1;
    }
    return a.localeCompare(b);
}

function fallbackName(appId: string): string {
    return appId?.split('.').pop() ?? appId;
}
