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

import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import {
    DataSinkInvocation,
    Pipeline,
    PipelineHealthStatus,
} from '../model/gen/streampipes-model';

export interface OutputSink {
    id?: string;
    configuration: DataSinkInvocation;
    destination?: string;
    running?: boolean;
    healthStatus?: PipelineHealthStatus;
    notifications?: string[];
}

export interface ManagedOutput {
    target: {
        key: string;
        name: string;
        streamId: string;
        shared: boolean;
        datasetRequired: boolean;
    };
    sinks: OutputSink[];
}

export interface ManagedOutputs {
    revision: string;
    running: boolean;
    editable: boolean;
    outputs: ManagedOutput[];
}

export interface OutputSinkChange {
    operation: 'ADD' | 'EDIT' | 'REMOVE';
    id?: string;
    configuration?: DataSinkInvocation;
}

// Compatibility boundary for the full producer editors.
export function outputSinks(
    pipelines: Pipeline[] = [],
    streamId?: string,
): OutputSink[] {
    return pipelines
        .filter(p => !streamId || p.streams[0]?.elementId === streamId)
        .map(p => ({
            id: p._id,
            configuration: p.actions[0],
            notifications: p.pipelineNotifications,
        }));
}

export function sinkPipelines(sinks: OutputSink[]): Pipeline[] {
    return sinks.map(sink =>
        Object.assign(new Pipeline(), {
            _id: sink.id,
            actions: [sink.configuration],
        }),
    );
}

@Injectable({ providedIn: 'root' })
export class ManagedOutputsService {
    private readonly http = inject(HttpClient);

    read(url: string): Observable<ManagedOutputs> {
        return this.http.get<ManagedOutputs>(url).pipe(
            map(view => {
                for (const output of view.outputs) {
                    for (const sink of output.sinks) {
                        sink.configuration = DataSinkInvocation.fromData(
                            sink.configuration,
                            new DataSinkInvocation(),
                        );
                    }
                }
                return view;
            }),
        );
    }

    change(
        url: string,
        revision: string,
        key: string,
        change: OutputSinkChange,
    ): Observable<void> {
        return this.http.put<void>(url, { revision, key, ...change });
    }
}
