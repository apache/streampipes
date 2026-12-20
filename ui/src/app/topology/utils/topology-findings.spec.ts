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
    TopologyFinding,
    TopologyFindings,
    TopologyNode,
} from '@streampipes/platform-services';
import {
    buildFindingRows,
    countBySeverity,
    filterFindingRows,
    ruleOptions,
} from './topology-findings';

function node(id: string): TopologyNode {
    return { id, type: id.split(':')[0], label: id } as TopologyNode;
}

function finding(
    rule: string,
    severity: TopologyFinding['severity'],
    nodeId: string,
    relatedNodeIds: string[] = [],
): TopologyFinding {
    return { rule, severity, nodeId, relatedNodeIds } as TopologyFinding;
}

const rules = [
    { id: 'broken-chain', label: 'Broken chain' },
    { id: 'orphaned-dataset', label: 'Orphaned dataset' },
    { id: 'unused-adapter', label: 'Unused adapter' },
] as never;

const findingList = [
    finding('broken-chain', 'ERROR', 'pipeline:p1', [
        'adapter:a1',
        'adapter:deleted',
    ]),
    finding('orphaned-dataset', 'INFO', 'dataset:d1'),
    finding('orphaned-dataset', 'INFO', 'dataset:deleted'),
];

const result = {
    rules,
    failedRules: [],
    findings: findingList,
    nodeTypes: [],
    nodes: [node('adapter:a1'), node('pipeline:p1'), node('dataset:d1')],
} as TopologyFindings;

describe('topology findings', () => {
    it('joins findings with their rules and the nodes the response names', () => {
        const rows = buildFindingRows(result);

        expect(rows[0].node?.id).toBe('pipeline:p1');
        expect(rows[0].rule?.label).toBe('Broken chain');
        expect(rows[0].related.map(related => related.id)).toEqual([
            'adapter:a1',
        ]);
        expect(rows[2].node).toBeUndefined();
    });

    it('filters by severity and rule', () => {
        const rows = buildFindingRows(result);

        expect(
            filterFindingRows(rows, { severity: 'INFO', rule: null }).length,
        ).toBe(2);
        expect(
            filterFindingRows(rows, { severity: null, rule: 'broken-chain' })
                .length,
        ).toBe(1);
        expect(
            filterFindingRows(rows, {
                severity: 'ERROR',
                rule: 'orphaned-dataset',
            }).length,
        ).toBe(0);
    });

    it('counts findings per severity and per checked rule', () => {
        const rows = buildFindingRows(result);

        expect(countBySeverity(rows)).toEqual({
            ERROR: 1,
            WARNING: 0,
            INFO: 2,
        });
        expect(
            ruleOptions(rules, rows).map(option => [
                option.rule.id,
                option.count,
            ]),
        ).toEqual([
            ['broken-chain', 1],
            ['orphaned-dataset', 2],
            ['unused-adapter', 0],
        ]);
    });
});
