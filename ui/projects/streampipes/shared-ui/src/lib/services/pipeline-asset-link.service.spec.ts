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

import '@angular/compiler';
import { DatasetMetadata } from '@streampipes/platform-services';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { PipelineAssetLinkService } from './pipeline-asset-link.service';

describe('PipelineAssetLinkService', () => {
    function setup(streams: Partial<DatasetMetadata>[]) {
        const service = Object.create(
            PipelineAssetLinkService.prototype,
        ) as PipelineAssetLinkService;
        Object.assign(service, {
            chartService: { getAllPersistedDataStreams: () => of(streams) },
        });
        return service;
    }

    it('links the datasets of the pipelines by element ID', async () => {
        const service = setup([
            {
                pipelineId: 'p1',
                elementId: 'dataset-1',
                measureName: 'Renamed dataset',
            },
            {
                pipelineId: 'p1',
                elementId: 'dataset-1',
                measureName: 'Renamed dataset',
            },
            {
                pipelineId: 'p2',
                elementId: 'dataset-2',
                measureName: 'Other dataset',
            },
        ]);

        const linkageData = await service.getLinkageData([
            { _id: 'p1', name: 'Pipeline 1' },
        ]);

        expect(linkageData).toEqual([
            { type: 'pipeline', id: 'p1', name: 'Pipeline 1' },
            { type: 'dataset', id: 'dataset-1', name: 'Renamed dataset' },
        ]);
    });
});
