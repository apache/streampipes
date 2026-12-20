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

import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { PlatformServicesCommons } from './commons.service';
import {
    EndpointResolutionResult,
    ImpactItem,
    TopologyFindings,
    TopologyGraph,
} from '../model/gen/streampipes-model';

export type TopologyDirection = 'up' | 'down' | 'both';

export interface TopologyGraphQuery {
    focus?: string;
    direction?: TopologyDirection;
    depth?: number;
    types?: string[];
    asset?: string;
    /** Build from the stored resources instead of the server's short-lived snapshot. */
    fresh?: boolean;
}

/**
 * Client for the admin-only topology API.
 */
@Injectable({ providedIn: 'root' })
export class TopologyService {
    private http = inject(HttpClient);
    private commons = inject(PlatformServicesCommons);

    getGraph(query: TopologyGraphQuery = {}): Observable<TopologyGraph> {
        let params = new HttpParams();
        if (query.focus) {
            params = params.set('focus', query.focus);
        }
        if (query.direction) {
            params = params.set('direction', query.direction);
        }
        if (query.depth !== undefined) {
            params = params.set('depth', String(query.depth));
        }
        if (query.types?.length) {
            params = params.set('types', query.types.join(','));
        }
        if (query.asset) {
            params = params.set('asset', query.asset);
        }
        if (query.fresh) {
            params = params.set('fresh', 'true');
        }
        return this.http
            .get(this.baseUrl, { params })
            .pipe(
                map(response =>
                    TopologyGraph.fromData(response as TopologyGraph),
                ),
            );
    }

    getImpact(
        nodeId: string,
        direction: Exclude<TopologyDirection, 'both'> = 'down',
        depth = 0,
    ): Observable<ImpactItem[]> {
        const params = new HttpParams()
            .set('nodeId', nodeId)
            .set('direction', direction)
            .set('depth', String(depth));
        return this.http
            .get(`${this.baseUrl}/impact`, { params })
            .pipe(
                map(response =>
                    (response as ImpactItem[]).map(item =>
                        ImpactItem.fromData(item),
                    ),
                ),
            );
    }

    /**
     * The findings of all rules, most severe first. With fresh, the server
     * checks the stored resources instead of its short-lived snapshot.
     */
    getFindings(fresh = false): Observable<TopologyFindings> {
        let params = new HttpParams();
        if (fresh) {
            params = params.set('fresh', 'true');
        }
        return this.http
            .get(`${this.baseUrl}/findings`, { params })
            .pipe(
                map(response =>
                    TopologyFindings.fromData(response as TopologyFindings),
                ),
            );
    }

    getEndpointResolutions(): Observable<EndpointResolutionResult[]> {
        return this.http
            .get(`${this.baseUrl}/endpoints`)
            .pipe(
                map(response =>
                    (response as EndpointResolutionResult[]).map(result =>
                        EndpointResolutionResult.fromData(result),
                    ),
                ),
            );
    }

    /**
     * Starts resolving endpoints again in the background, for one adapter or
     * pipeline, or for all of them without a resource id.
     */
    refreshEndpoints(resourceId?: string): Observable<void> {
        let params = new HttpParams();
        if (resourceId) {
            params = params.set('resourceId', resourceId);
        }
        return this.http.post<void>(`${this.baseUrl}/endpoints/refresh`, null, {
            params,
        });
    }

    private get baseUrl(): string {
        return `${this.commons.apiBasePath}/admin/topology`;
    }
}
