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
import { provideHttpClient } from '@angular/common/http';
import {
    HttpTestingController,
    provideHttpClientTesting,
} from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { TopologyService } from './topology.service';

describe('TopologyService', () => {
    let service: TopologyService;
    let http: HttpTestingController;
    const base = '/streampipes-backend/api/v2/admin/topology';

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [provideHttpClient(), provideHttpClientTesting()],
        });
        service = TestBed.inject(TopologyService);
        http = TestBed.inject(HttpTestingController);
    });

    afterEach(() => http.verify());

    it('asks for a fresh graph only when requested', () => {
        service.getGraph({ fresh: true }).subscribe();

        const request = http.expectOne(r => r.url === base);
        expect(request.request.params.get('fresh')).toBe('true');
        request.flush({
            nodeTypes: [],
            nodes: [],
            edges: [],
            truncated: false,
        });
    });

    it('requests the graph with only the given query parameters', () => {
        let nodes = -1;
        service
            .getGraph({ asset: 'line-1', types: ['adapter', 'chart'] })
            .subscribe(graph => (nodes = graph.nodes.length));

        const request = http.expectOne(r => r.url === base);
        expect(request.request.params.get('asset')).toBe('line-1');
        expect(request.request.params.get('types')).toBe('adapter,chart');
        expect(request.request.params.has('focus')).toBe(false);
        expect(request.request.params.has('fresh')).toBe(false);
        request.flush({
            nodeTypes: [],
            nodes: [{ id: 'adapter:a1' }],
            edges: [],
            truncated: false,
        });

        expect(nodes).toBe(1);
    });

    it('requests the impact with node id, direction and depth', () => {
        let depth = -1;
        service
            .getImpact('adapter:a1', 'up', 2)
            .subscribe(items => (depth = items[0].depth));

        const request = http.expectOne(r => r.url === base + '/impact');
        expect(request.request.params.get('nodeId')).toBe('adapter:a1');
        expect(request.request.params.get('direction')).toBe('up');
        expect(request.request.params.get('depth')).toBe('2');
        request.flush([{ node: { id: 'pipeline:p1' }, depth: 1, path: [] }]);

        expect(depth).toBe(1);
    });

    it('starts an endpoint refresh for one resource or all of them', () => {
        service.refreshEndpoints('adapter-1').subscribe();
        service.refreshEndpoints().subscribe();

        const requests = http.match(r => r.url === base + '/endpoints/refresh');
        expect(requests.map(r => r.request.method)).toEqual(['POST', 'POST']);
        expect(requests[0].request.params.get('resourceId')).toBe('adapter-1');
        expect(requests[1].request.params.has('resourceId')).toBe(false);
        requests.forEach(r => r.flush(null));
    });

    it('requests the findings, fresh only when asked', () => {
        let rules: string[] = [];
        service
            .getFindings()
            .subscribe(findings => (rules = findings.rules.map(r => r.id)));
        service.getFindings(true).subscribe();

        const requests = http.match(r => r.url === base + '/findings');
        expect(requests[0].request.params.has('fresh')).toBe(false);
        expect(requests[1].request.params.get('fresh')).toBe('true');
        requests.forEach(r =>
            r.flush({
                rules: [{ id: 'broken-chain', label: 'Broken chain' }],
                failedRules: [],
                findings: [],
                nodeTypes: [],
                nodes: [],
            }),
        );

        expect(rules).toEqual(['broken-chain']);
    });
});
