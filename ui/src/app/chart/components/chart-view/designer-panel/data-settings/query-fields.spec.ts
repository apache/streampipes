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
import { SourceConfig } from '@streampipes/platform-services';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';
import { chartDataset } from './chart-dataset.fixture';
import { buildQueryFields } from './query-fields';

const fields = new ChartFieldProviderService();
function source(): SourceConfig {
    return {
        measureName: 'test',
        measure: chartDataset('test', ['site'], ['b', 'a', 'c']),
        queryType: 'raw',
        queryConfig: {
            selectedFilters: [],
            groupBy: [{ runtimeName: 'site', selected: true, numeric: false }],
        },
    };
}

describe('Query fields', () => {
    it('selects only the first three defaults without mutating schema order or the saved query', () => {
        const input = source();
        const snapshot = structuredClone(input);
        const raw = buildQueryFields(input, fields, true);
        expect(
            raw.fields.filter(f => f.selected).map(f => f.runtimeName),
        ).toEqual(['a', 'b', 'c']);
        expect(raw.fields[0].aggregations).toEqual(['MEAN']);
        expect(raw.fields[3].aggregations).toEqual(['MODE']);
        expect(raw.groupBy).toEqual(input.queryConfig.groupBy);
        expect(input).toEqual(snapshot);
    });
    it('keeps explicit deselection, aggregation choices and grouping when hiding dimensions', () => {
        const input = source();
        input.queryType = 'aggregated';
        input.queryConfig.fields = [
            {
                runtimeName: 'b',
                aggregations: ['MAX', 'MIN'],
                selected: false,
                numeric: true,
            },
        ];
        const query = buildQueryFields(input, fields, false);
        expect(query.fields.map(f => f.runtimeName)).toEqual(['a', 'b', 'c']);
        expect(query.fields[1].aggregations).toEqual(['MAX', 'MIN']);
        expect(query.fields.some(f => f.selected)).toBe(false);
        expect(query.groupBy).toEqual(input.queryConfig.groupBy);
    });

    it('preserves saved dimension order and drops stale groups', () => {
        const input = source();
        input.measure.eventSchema.eventProperties[2].propertyScope =
            'DIMENSION_PROPERTY';
        input.queryConfig.groupBy.push(
            { runtimeName: 'a', selected: true, numeric: true },
            { runtimeName: 'removed', selected: true, numeric: false },
        );
        expect(
            buildQueryFields(input, fields, false).groupBy.map(
                f => f.runtimeName,
            ),
        ).toEqual(['site', 'a']);
    });
});
