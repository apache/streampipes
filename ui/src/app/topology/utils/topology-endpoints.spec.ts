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
import {
    EndpointResolutionResult,
    TopologyNode,
} from '@streampipes/platform-services';
import { buildEndpointRows, connectorOptions } from './topology-endpoints';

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

function node(id: string, label: string): TopologyNode {
    return { id, type: id.split(':')[0], label } as TopologyNode;
}

describe('buildEndpointRows', () => {
    const nodes = new Map([
        ['adapter:a1', node('adapter:a1', 'Press 2')],
        ['adapter:a2', node('adapter:a2', 'Press 1')],
        ['adapter:a3', node('adapter:a3', 'Oven')],
    ]);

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
        expect(rows[1].endpointNodeId).toBe(
            'inbound-endpoint:opc.tcp://plc:4840',
        );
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

    it('falls back to the resource id without a topology node', () => {
        const rows = buildEndpointRows(
            [result('gone', ['opc.tcp://plc:4840'])],
            new Map(),
        );

        expect(rows[0].resourceLabel).toBe('gone');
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
