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
    TopologyFinding,
    TopologyFindingRuleDescription,
    TopologyFindings,
    TopologyFindingSeverity,
    TopologyNode,
} from '@streampipes/platform-services';

export const SEVERITIES: TopologyFindingSeverity[] = [
    'ERROR',
    'WARNING',
    'INFO',
];

/** One finding with the nodes it names, found in the loaded graph. */
export interface FindingRow {
    finding: TopologyFinding;
    rule?: TopologyFindingRuleDescription;
    /** Undefined only if the server did not send the node. */
    node?: TopologyNode;
    related: TopologyNode[];
}

export interface FindingFilter {
    severity: TopologyFindingSeverity | null;
    rule: string | null;
}

/** Number of findings per rule, for the rules that were checked. */
export interface RuleOption {
    rule: TopologyFindingRuleDescription;
    count: number;
}

/**
 * Joins findings with their rules and with the nodes the response names.
 */
export function buildFindingRows(result: TopologyFindings): FindingRow[] {
    const nodes = new Map((result.nodes ?? []).map(node => [node.id, node]));
    const rules = new Map((result.rules ?? []).map(rule => [rule.id, rule]));
    return (result.findings ?? []).map(finding => ({
        finding,
        rule: rules.get(finding.rule),
        node: nodes.get(finding.nodeId),
        related: (finding.relatedNodeIds ?? [])
            .map(id => nodes.get(id))
            .filter((node): node is TopologyNode => node !== undefined),
    }));
}

export function filterFindingRows(
    rows: FindingRow[],
    filter: FindingFilter,
): FindingRow[] {
    return rows.filter(
        row =>
            (!filter.severity || row.finding.severity === filter.severity) &&
            (!filter.rule || row.finding.rule === filter.rule),
    );
}

export function countBySeverity(
    rows: FindingRow[],
): Record<TopologyFindingSeverity, number> {
    const counts: Record<TopologyFindingSeverity, number> = {
        ERROR: 0,
        WARNING: 0,
        INFO: 0,
    };
    rows.forEach(row => counts[row.finding.severity]++);
    return counts;
}

/** Every checked rule with its number of findings, in rule order. */
export function ruleOptions(
    rules: TopologyFindingRuleDescription[],
    rows: FindingRow[],
): RuleOption[] {
    return rules.map(rule => ({
        rule,
        count: rows.filter(row => row.finding.rule === rule.id).length,
    }));
}
