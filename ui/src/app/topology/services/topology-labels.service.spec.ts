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
import { TopologyNodeType } from '@streampipes/platform-services';
import { beforeEach, describe, expect, it } from 'vitest';
import { node } from '../utils/topology-test-data';
import { TopologyLabelsService } from './topology-labels.service';

function type(
    id: string,
    label: string,
    detailRoute?: string,
): TopologyNodeType {
    return {
        id,
        label,
        icon: 'circle',
        layer: 'PROCESS',
        contributedBy: 'test',
        detailRoute,
    } as TopologyNodeType;
}

describe('TopologyLabelsService', () => {
    let labels: TopologyLabelsService;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: TranslateService,
                    useValue: {
                        instant: (key: string) => `t(${key})`,
                        getCurrentLang: () => 'de',
                    },
                },
            ],
        });
        labels = TestBed.inject(TopologyLabelsService);
    });

    it('builds the detail route from the route template of the type', () => {
        expect(
            labels.detailRoute(
                node('ai1', 'ai-pipeline'),
                type(
                    'ai-pipeline',
                    'AI pipeline',
                    '/ai-pipelines/details/{elementId}',
                ),
            ),
        ).toEqual({
            commands: ['/ai-pipelines', 'details', 'ai1'],
            queryParams: {},
        });
    });

    it('passes the query string of the template on as query parameters', () => {
        expect(
            labels.detailRoute(
                node('m1', 'insights-machine-state-log'),
                type(
                    'insights-machine-state-log',
                    'Machine state log',
                    '/insights/{elementId}/plant-view?tab=machine-state&line={elementId}',
                ),
            ),
        ).toEqual({
            commands: ['/insights', 'm1', 'plant-view'],
            queryParams: { tab: 'machine-state', line: 'm1' },
        });
    });

    it('has no detail route without a template or element id', () => {
        expect(
            labels.detailRoute(
                node('ai1', 'ai-pipeline'),
                type('ai-pipeline', 'AI pipeline'),
            ),
        ).toBeUndefined();
        expect(
            labels.detailRoute(
                { ...node('x', 'ai-pipeline'), elementId: undefined },
                type('ai-pipeline', 'AI pipeline', '/ai-pipelines/{elementId}'),
            ),
        ).toBeUndefined();
    });

    it('shows the context of a node after its type', () => {
        const station = {
            ...node('st1', 'insights-production-log', 'Station 10'),
            attributes: { context: 'Line 1' },
        };
        const logType = type('insights-production-log', 'Production log');

        expect(labels.nodeSubtitle(station, logType)).toBe(
            't(Production log) · Line 1',
        );
        expect(
            labels.nodeSubtitle(node('l1', 'insights-production-log'), logType),
        ).toBe('t(Production log)');
    });

    it('breaks technical names after their separators', () => {
        expect(labels.breakParts('broker.plant:1883/a_b')).toEqual([
            'broker.',
            'plant:',
            '1883/',
            'a_',
            'b',
        ]);
    });

    it('translates the label of contributed types', () => {
        expect(
            labels.typeLabel('ai-pipeline', type('ai-pipeline', 'AI pipeline')),
        ).toBe('t(AI pipeline)');
        expect(labels.typeLabel('unknown')).toBe('unknown');
    });
});
