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

import { describe, expect, it } from 'vitest';
import { EndpointResolutionResult } from '@streampipes/platform-services';
import {
    buildEndpointRows,
    connectorOptions,
    indexEndpointGraph,
} from './topology-endpoints';
import { edge, graph, node } from './topology-test-data';

function result(
    resourceId: string,
    uris: string[],
    overrides: Partial<EndpointResolutionResult> = {},
): EndpointResolutionResult {
    return {
        elementId: 'adapter:' + resourceId,
        resourceType: 'ADAPTER',
        resourceId,
        appId: 'org.example.opcua',
        status: 'OK',
        endpoints: uris.map(uri => ({
            uri,
            protocol: 'OPC UA',
            direction: 'INBOUND',
            attributes: [
                { key: 'securityMode', label: 'Security mode', value: 'NONE' },
            ],
        })),
        ...overrides,
    } as EndpointResolutionResult;
}

const isEndpoint = (typeId: string) => typeId.endsWith('-endpoint');

// Node ids deliberately differ from the backend's <type>:<key> scheme: rows
// must find their nodes through the graph, not by building ids.
const PLC = node('n-plc', 'inbound-endpoint', 'opc.tcp://plc:4840');
const OVEN = node('n-oven', 'inbound-endpoint', 'opc.tcp://oven:4840');

function adapter(nodeId: string, elementId: string, label: string) {
    return { ...node(nodeId, 'adapter', label), elementId };
}

describe('buildEndpointRows', () => {
    const nodes = indexEndpointGraph(
        graph(
            [
                PLC,
                OVEN,
                adapter('n-a1', 'a1', 'Press 2'),
                adapter('n-a2', 'a2', 'Press 1'),
                adapter('n-a3', 'a3', 'Oven'),
            ],
            [
                edge('n-plc', 'n-a1'),
                edge('n-plc', 'n-a2'),
                edge('n-oven', 'n-a3'),
            ],
        ),
        isEndpoint,
    );

    it('groups rows by endpoint and sorts resources inside a group', () => {
        const rows = buildEndpointRows(
            [
                result('a1', ['opc.tcp://plc:4840']),
                result('a3', ['opc.tcp://oven:4840']),
                result('a2', ['opc.tcp://plc:4840']),
            ],
            nodes,
        );

        expect(rows.map(row => [row.uri, row.resourceLabel])).toEqual([
            ['opc.tcp://oven:4840', 'Oven'],
            ['opc.tcp://plc:4840', 'Press 1'],
            ['opc.tcp://plc:4840', 'Press 2'],
        ]);
        expect(rows.map(row => row.groupStart)).toEqual([true, true, false]);
        expect(rows.map(row => row.groupSize)).toEqual([1, 2, 0]);
        expect(rows[1].endpoint).toBe(PLC);
        expect(rows[1].resource.id).toBe('n-a2');
    });

    it('lists failed resolutions without endpoint at the end', () => {
        const rows = buildEndpointRows(
            [
                result('a1', [], { status: 'FAILED', error: 'timeout' }),
                result('a3', ['opc.tcp://oven:4840']),
            ],
            nodes,
        );

        expect(rows.map(row => row.uri)).toEqual(['opc.tcp://oven:4840', null]);
        expect(rows[1].error).toBe('timeout');
    });

    it('filters by endpoint, resource and attribute values', () => {
        const results = [
            result('a1', ['opc.tcp://plc:4840']),
            result('a3', ['opc.tcp://oven:4840']),
        ];

        expect(buildEndpointRows(results, nodes, 'oven')).toHaveLength(1);
        expect(buildEndpointRows(results, nodes, 'press')).toHaveLength(1);
        expect(buildEndpointRows(results, nodes, 'none')).toHaveLength(2);
    });

    it('falls back to the resource id and plain text without graph nodes', () => {
        const rows = buildEndpointRows(
            [result('gone', ['opc.tcp://plc:4840'])],
            nodes,
        );

        expect(rows[0].resourceLabel).toBe('gone');
        expect(rows[0].resource).toBeUndefined();
        expect(rows[0].endpoint).toBeUndefined();
    });

    it('finds a resource without endpoint edges by its element id', () => {
        const index = indexEndpointGraph(
            graph([adapter('n-a9', 'a9', 'Mixer')], []),
            isEndpoint,
        );

        const rows = buildEndpointRows(
            [result('a9', [], { status: 'FAILED' })],
            index,
        );

        expect(rows[0].resource.id).toBe('n-a9');
    });
});

describe('connectorOptions', () => {
    it('names connectors after their description and counts failures', () => {
        const options = connectorOptions(
            [
                result('a1', ['opc.tcp://plc:4840']),
                result('a2', [], { status: 'FAILED' }),
                result('s1', ['tcp://broker:1883'], {
                    appId: 'org.example.mqtt.sink',
                    resourceType: 'DATA_SINK',
                }),
            ],
            new Map([['org.example.opcua', 'OPC UA']]),
        );

        expect(options).toEqual([
            {
                appId: 'org.example.opcua',
                name: 'OPC UA',
                type: 'ADAPTER',
                resources: 2,
                failed: 1,
            },
            {
                appId: 'org.example.mqtt.sink',
                name: 'sink',
                type: 'DATA_SINK',
                resources: 1,
                failed: 0,
            },
        ]);
    });
});
