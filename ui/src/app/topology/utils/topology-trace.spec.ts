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
import { edgeKey, traceLineage } from './topology-trace';
import { edge } from './topology-test-data';

// opc -> a1 -> p1 -> d1 -> c1
//               \-> out
const EDGES = [
    edge('opc', 'a1'),
    edge('a1', 'p1'),
    edge('p1', 'd1'),
    edge('p1', 'out'),
    edge('d1', 'c1'),
];

describe('traceLineage', () => {
    it('follows the data flow downstream', () => {
        const lineage = traceLineage(EDGES, 'a1', 'down', 0);

        expect([...lineage.nodes].sort()).toEqual([
            'a1',
            'c1',
            'd1',
            'out',
            'p1',
        ]);
        expect(lineage.edges.has(edgeKey(edge('opc', 'a1')))).toBe(false);
    });

    it('follows the data flow upstream', () => {
        const lineage = traceLineage(EDGES, 'd1', 'up', 0);

        expect([...lineage.nodes].sort()).toEqual(['a1', 'd1', 'opc', 'p1']);
    });

    it('combines both directions without side branches', () => {
        const lineage = traceLineage(EDGES, 'd1', 'both', 0);

        expect(lineage.nodes.has('out')).toBe(false);
        expect(lineage.nodes.has('c1')).toBe(true);
        expect(lineage.nodes.has('opc')).toBe(true);
    });

    it('limits the number of hops', () => {
        const lineage = traceLineage(EDGES, 'a1', 'down', 1);

        expect([...lineage.nodes].sort()).toEqual(['a1', 'p1']);
        expect([...lineage.edges]).toEqual([edgeKey(edge('a1', 'p1'))]);
    });
});
