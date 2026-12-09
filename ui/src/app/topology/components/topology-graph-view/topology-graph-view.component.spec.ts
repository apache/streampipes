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
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import {
    AssetManagementService,
    TopologyGraph,
    TopologyService,
} from '@streampipes/platform-services';
import { DialogService } from '@streampipes/shared-ui';
import { of, Subject } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { graph, node } from '../../utils/topology-test-data';
import { TopologyGraphViewComponent } from './topology-graph-view.component';

describe('TopologyGraphViewComponent', () => {
    let responses: Subject<TopologyGraph>[];

    beforeEach(() => {
        responses = [];
        TestBed.configureTestingModule({
            imports: [TopologyGraphViewComponent],
            providers: [
                {
                    provide: TopologyService,
                    useValue: {
                        getGraph: vi.fn(() => {
                            const response = new Subject<TopologyGraph>();
                            responses.push(response);
                            return response;
                        }),
                        getFindings: () =>
                            of({
                                rules: [],
                                failedRules: [],
                                findings: [],
                                nodeTypes: [],
                                nodes: [],
                            }),
                    },
                },
                {
                    provide: AssetManagementService,
                    useValue: { getAllAssets: () => of([]) },
                },
                { provide: TranslateService, useValue: { instant: k => k } },
                { provide: DialogService, useValue: {} },
                {
                    provide: ActivatedRoute,
                    useValue: {
                        snapshot: { queryParamMap: convertToParamMap({}) },
                    },
                },
            ],
        }).overrideComponent(TopologyGraphViewComponent, {
            set: { template: '', imports: [] },
        });
    });

    it('keeps the graph of the latest load when an earlier response arrives last', () => {
        const fixture = TestBed.createComponent(TopologyGraphViewComponent);
        fixture.detectChanges();
        const component = fixture.componentInstance as unknown as {
            changeAsset(assetId: string | null): void;
            graph(): TopologyGraph | null;
            loading(): boolean;
        };

        component.changeAsset('line-1');
        component.changeAsset('line-2');
        const line2 = graph([node('a2', 'adapter')], []);
        responses[2].next(line2);
        responses[1].next(graph([node('a1', 'adapter')], []));

        expect(component.graph()).toBe(line2);
        expect(component.loading()).toBe(false);
    });

    it('loads fresh on open and uses the snapshot for filter changes', () => {
        const fixture = TestBed.createComponent(TopologyGraphViewComponent);
        fixture.detectChanges();
        const getGraph = TestBed.inject(TopologyService).getGraph;

        (
            fixture.componentInstance as unknown as {
                changeAsset(assetId: string | null): void;
            }
        ).changeAsset('line-1');

        expect(getGraph).toHaveBeenNthCalledWith(1, {
            asset: undefined,
            fresh: true,
        });
        expect(getGraph).toHaveBeenNthCalledWith(2, {
            asset: 'line-1',
            fresh: false,
        });
    });
});
