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
    /** Topology node id of the endpoint, for "show in graph". */
    endpointNodeId?: string;
    /** First row of its endpoint group; only that row shows the endpoint. */
    groupStart: boolean;
    groupSize: number;
    resourceNodeId: string;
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
 * One row per endpoint and resource, sorted and grouped by endpoint URI.
 * Failed resolutions get a row without endpoint at the end.
 */
export function buildEndpointRows(
    results: EndpointResolutionResult[],
    nodesById: Map<string, TopologyNode>,
    search = '',
): EndpointRow[] {
    const rows: EndpointRow[] = [];
    results.forEach(result => {
        const resourceNodeId =
            (result.resourceType === 'ADAPTER' ? 'adapter:' : 'pipeline:') +
            result.resourceId;
        const resource = nodesById.get(resourceNodeId);
        const base = {
            resultId: result.elementId,
            resourceNodeId,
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
                endpointNodeId:
                    (endpoint.direction === 'OUTBOUND'
                        ? 'outbound-endpoint:'
                        : 'inbound-endpoint:') + endpoint.uri,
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
