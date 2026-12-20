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

import { TestBed } from '@angular/core/testing';
import { TranslateService } from '@ngx-translate/core';
import { beforeEach, describe, expect, it } from 'vitest';
import { node, TYPES } from '../utils/topology-test-data';
import { TopologyLabelsService } from './topology-labels.service';
import { TopologyTypes } from './topology-types';

describe('TopologyTypes', () => {
    let types: TopologyTypes;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: TranslateService,
                    useValue: {
                        instant: (key: string) => key,
                        getCurrentLang: () => 'en',
                    },
                },
            ],
        });
        types = TestBed.inject(TopologyLabelsService).forTypes([
            ...TYPES,
            {
                id: 'ai-pipeline',
                label: 'AI pipeline',
                icon: 'psychology',
                layer: 'PROCESS',
                contributedBy: 'bytefabrik',
                detailRoute: '/ai-pipelines/details/{elementId}',
            },
        ] as never);
    });

    it('answers icon, label and route from the type of a node', () => {
        const aiPipeline = node('ai1', 'ai-pipeline');

        expect(types.icon(aiPipeline)).toBe('psychology');
        expect(types.label(aiPipeline)).toBe('AI pipeline');
        expect(types.route(aiPipeline)?.commands).toEqual([
            '/ai-pipelines',
            'details',
            'ai1',
        ]);
    });

    it('falls back to a neutral icon for an unknown type', () => {
        const unknown = node('x1', 'unknown');

        expect(types.icon(unknown)).toBe('circle');
        expect(types.label(unknown)).toBe('unknown');
        expect(types.route(unknown)).toBeUndefined();
    });

    it('counts nodes per type in type order, with or without empty types', () => {
        const nodes = [
            node('p1', 'pipeline'),
            node('a1', 'adapter'),
            node('p2', 'pipeline'),
        ];

        expect(
            types.counts(nodes).map(count => [count.typeId, count.count]),
        ).toEqual([
            ['adapter', 1],
            ['pipeline', 2],
        ]);
        expect(types.counts(nodes, true)).toHaveLength(TYPES.length + 1);
    });
});
