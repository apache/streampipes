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

import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import {
    getSourceConfigDatasetIdentifier,
    SourceConfig,
} from '../model/datalake/data-lake-query-config.model';
import { DatasetMetadata } from '../model/gen/streampipes-model';
import { DataViewQueryGeneratorService } from './data-view-query-generator.service';

function makeSourceConfig(overrides: Partial<SourceConfig>): SourceConfig {
    return {
        measureName: 'Current name',
        queryConfig: { selectedFilters: [], limit: 10, page: 1 },
        queryType: 'raw',
        ...overrides,
    };
}

describe('getSourceConfigDatasetIdentifier', () => {
    it('prefers the dataset ID', () => {
        const measure = { elementId: 'embedded-id' } as DatasetMetadata;
        expect(
            getSourceConfigDatasetIdentifier(
                makeSourceConfig({ datasetId: 'dataset-id', measure }),
            ),
        ).toBe('dataset-id');
    });

    it('falls back to the name without a dataset ID, ignoring the embedded dataset', () => {
        const measure = { elementId: 'embedded-id' } as DatasetMetadata;
        expect(
            getSourceConfigDatasetIdentifier(makeSourceConfig({ measure })),
        ).toBe('Current name');
        expect(getSourceConfigDatasetIdentifier(makeSourceConfig({}))).toBe(
            'Current name',
        );
    });
});

describe('DataViewQueryGeneratorService', () => {
    function setup() {
        const service = Object.create(
            DataViewQueryGeneratorService.prototype,
        ) as DataViewQueryGeneratorService;
        const getData = vi.fn(() => of({}));
        Object.assign(service, { dataLakeRestService: { getData } });
        return { service, getData };
    }

    it('queries the dataset by its ID', () => {
        const { service, getData } = setup();
        const sourceConfig = makeSourceConfig({ datasetId: 'dataset-id' });

        service.generateObservables(0, 1, {
            sourceConfigs: [sourceConfig],
            ignoreMissingValues: false,
            ignoreTooMuchDataWarning: false,
        });

        expect(getData).toHaveBeenCalledWith(
            'dataset-id',
            expect.anything(),
            true,
        );
    });

    it('keeps the result cap when leaving automatic aggregation', () => {
        const { service } = setup();
        const source = makeSourceConfig({ queryType: 'aggregated' });
        source.queryConfig.autoAggregate = true;
        const query = () => service.generateQuery(0, 1, source, false, 5000);
        expect(query().autoAggregate).toBe(true);
        expect(query().maximumAmountOfEvents).toBeUndefined();

        source.queryType = 'raw';
        expect(query()).toMatchObject({
            maximumAmountOfEvents: 5000,
            limit: 10,
            page: 0,
        });
        expect(query().autoAggregate).toBeFalsy();
        source.queryType = 'single';
        expect(query()).toMatchObject({
            maximumAmountOfEvents: 5000,
            limit: 1,
        });
        expect(
            service.generateQuery(0, 1, source, false).maximumAmountOfEvents,
        ).toBeUndefined();
    });

    it('sends the dataset ID in batched queries', () => {
        const { service } = setup();

        const query = service.generateQuery(
            0,
            1,
            makeSourceConfig({ datasetId: 'dataset-id' }),
            false,
            -1,
            true,
        );

        expect(query.measureName).toBe('dataset-id');
    });
});
