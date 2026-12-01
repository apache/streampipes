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
    COLUMN_GAP,
    edgePath,
    layoutTopology,
    NODE_HEIGHT,
    clampScale,
    fitScale,
    MAX_SCALE,
    MIN_FIT_SCALE,
    MIN_SCALE,
    NODE_WIDTH,
    PADDING,
    ROW_GAP,
} from './topology-layout';
import { edge, graph, node } from './topology-test-data';

describe('layoutTopology', () => {
    it('places nodes in one column per layer, in layer order', () => {
        const layout = layoutTopology(
            graph(
                [
                    node('c1', 'chart'),
                    node('a1', 'adapter'),
                    node('p1', 'pipeline'),
                ],
                [edge('a1', 'p1')],
            ),
        );

        expect(layout.columns.map(column => column.layer)).toEqual([
            'INGEST',
            'PROCESS',
            'CONSUME',
        ]);
        expect(layout.columns.map(column => column.count)).toEqual([1, 1, 1]);
        expect(layout.positions.get('a1').x).toBe(PADDING);
        expect(layout.positions.get('p1').x).toBe(
            PADDING + NODE_WIDTH + COLUMN_GAP,
        );
        expect(layout.positions.get('c1').column).toBe(2);
    });

    it('keeps a node without upstream in the column of its layer', () => {
        const layout = layoutTopology(
            graph([node('a1', 'adapter'), node('orphan', 'dataset')], []),
        );

        expect(layout.positions.get('orphan').column).toBe(1);
    });

    it('orders a column by the position of its neighbours to avoid crossings', () => {
        const layout = layoutTopology(
            graph(
                [
                    node('a', 'adapter', 'a'),
                    node('b', 'adapter', 'b'),
                    node('pa', 'pipeline', 'z-for-a'),
                    node('pb', 'pipeline', 'y-for-b'),
                ],
                [edge('a', 'pa'), edge('b', 'pb')],
            ),
        );

        expect(layout.positions.get('pa').y).toBeLessThan(
            layout.positions.get('pb').y,
        );
    });

    it('sizes the stage to the largest column', () => {
        const layout = layoutTopology(
            graph(
                [
                    node('a1', 'adapter'),
                    node('a2', 'adapter'),
                    node('p1', 'pipeline'),
                ],
                [],
            ),
        );

        expect(layout.height).toBe(
            layout.positions.get('a1').y + 2 * NODE_HEIGHT + ROW_GAP + PADDING,
        );
        expect(layout.width).toBe(PADDING * 2 + 2 * NODE_WIDTH + COLUMN_GAP);
    });

    it('splits a layer into columns when its nodes feed each other', () => {
        const layout = layoutTopology(
            graph(
                [
                    node('a1', 'adapter'),
                    node('ai', 'pipeline'),
                    node('out', 'pipeline'),
                    node('other', 'pipeline'),
                    node('d1', 'dataset'),
                ],
                [edge('a1', 'ai'), edge('ai', 'out'), edge('out', 'd1')],
            ),
        );

        expect(layout.positions.get('ai').column).toBe(1);
        expect(layout.positions.get('other').column).toBe(1);
        expect(layout.positions.get('out').column).toBe(2);
        expect(layout.positions.get('d1').column).toBe(3);
        expect(layout.columns).toEqual([
            { layer: 'INGEST', x: PADDING, width: NODE_WIDTH, count: 1 },
            {
                layer: 'PROCESS',
                x: PADDING + NODE_WIDTH + COLUMN_GAP,
                width: 2 * NODE_WIDTH + COLUMN_GAP,
                count: 3,
            },
            {
                layer: 'STORE',
                x: PADDING + 3 * (NODE_WIDTH + COLUMN_GAP),
                width: NODE_WIDTH,
                count: 1,
            },
        ]);
        expect(layout.width).toBe(
            PADDING * 2 + 4 * NODE_WIDTH + 3 * COLUMN_GAP,
        );
    });

    it('places a chain inside a layer from left to right and survives cycles', () => {
        const chain = layoutTopology(
            graph(
                [
                    node('p1', 'pipeline'),
                    node('p2', 'pipeline'),
                    node('p3', 'pipeline'),
                ],
                [edge('p2', 'p3'), edge('p1', 'p2'), edge('p1', 'p3')],
            ),
        );
        expect(
            ['p1', 'p2', 'p3'].map(id => chain.positions.get(id).column),
        ).toEqual([0, 1, 2]);

        const cycle = layoutTopology(
            graph(
                [node('p1', 'pipeline'), node('p2', 'pipeline')],
                [edge('p1', 'p2'), edge('p2', 'p1')],
            ),
        );
        expect(cycle.nodes).toHaveLength(2);
    });

    it('returns an empty layout for an empty graph', () => {
        const layout = layoutTopology(graph([], []));

        expect(layout.nodes).toEqual([]);
        expect(layout.columns).toEqual([]);
    });

    it('draws edges from the right side of the source to the left side of the target', () => {
        const layout = layoutTopology(
            graph(
                [node('a1', 'adapter'), node('p1', 'pipeline')],
                [edge('a1', 'p1')],
            ),
        );
        const path = edgePath(
            layout.positions.get('a1'),
            layout.positions.get('p1'),
        );

        expect(path.startsWith(`M ${PADDING + NODE_WIDTH} `)).toBe(true);
        expect(
            path.endsWith(
                `${PADDING + NODE_WIDTH + COLUMN_GAP} ${layout.positions.get('p1').y + NODE_HEIGHT / 2}`,
            ),
        ).toBe(true);
    });
});

describe('fitScale', () => {
    it('keeps 100 % when the layout fits', () => {
        expect(fitScale({ width: 800, height: 400 }, 1000, 600)).toBe(1);
    });

    it('shrinks to the tighter dimension', () => {
        expect(fitScale({ width: 1600, height: 400 }, 1200, 600)).toBe(0.75);
    });

    it('does not shrink below the minimum fit scale', () => {
        expect(fitScale({ width: 4000, height: 400 }, 1000, 600)).toBe(
            MIN_FIT_SCALE,
        );
    });

    it('keeps 100 % before the viewport is measured', () => {
        expect(fitScale({ width: 4000, height: 400 }, 0, 0)).toBe(1);
    });
});

describe('clampScale', () => {
    it('limits zoom to the allowed range', () => {
        expect(clampScale(0.1)).toBe(MIN_SCALE);
        expect(clampScale(3)).toBe(MAX_SCALE);
        expect(clampScale(0.8)).toBe(0.8);
    });
});
