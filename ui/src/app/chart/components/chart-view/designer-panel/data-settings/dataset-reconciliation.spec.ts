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
    DataExplorerField,
    DataType,
    QueryConfig,
    SelectedFilter,
} from '@streampipes/platform-services';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';
import { chartDataset, selectedDimension } from './chart-dataset.fixture';
import { reconcileDataset } from './dataset-reconciliation';

const provider = new ChartFieldProviderService();

function filter(runtimeName: string, value: string): SelectedFilter {
    return {
        field: { runtimeName, measure: 'previous' } as DataExplorerField,
        operator: '=',
        value,
    };
}

describe('Dataset reconciliation', () => {
    it('keeps compatible numeric aggregations and flags semantic changes', () => {
        const previous = chartDataset('previous', [], ['speed']);
        const next = chartDataset('next', [], ['speed']);
        Object.assign(next.eventSchema.eventProperties[0], {
            runtimeType: DataType.INTEGER,
            semanticType: 'updated',
        });
        const fields = [
            {
                runtimeName: 'speed',
                selected: true,
                numeric: true,
                aggregations: ['MAX'],
            },
        ];
        const { query, changes } = reconcileDataset(
            previous,
            next,
            { fields, selectedFilters: [] },
            provider,
            false,
        );
        expect(query.fields).toEqual(fields);
        expect(changes.changedFields).toEqual(['speed']);
        expect(changes.removedFields).toEqual([]);
    });

    it('removes incompatible grouping and active filters but does not warn for drafts', () => {
        const previous = chartDataset('previous', ['line', 'draft']);
        const next = chartDataset('next', [], ['line']);
        const { query, changes } = reconcileDataset(
            previous,
            next,
            {
                groupBy: [selectedDimension('line')],
                selectedFilters: [filter('draft', ''), filter('line', 'A')],
            },
            provider,
            true,
        );
        expect(query.groupBy).toEqual([]);
        expect(query.selectedFilters).toEqual([]);
        expect(changes.removedGroups).toEqual(['line']);
        expect(changes.removedFilters).toEqual(['line']);
    });

    it('drops an incompatible nested expression as a whole and leaves the original query intact for undo', () => {
        const original: QueryConfig = {
            selectedFilters: [filter('line', 'A')],
            filterExpression: {
                type: 'group',
                operator: 'AND',
                children: [
                    {
                        type: 'condition',
                        field: 'line',
                        operator: '=',
                        condition: 'A',
                    },
                    {
                        type: 'group',
                        operator: 'OR',
                        children: [
                            {
                                type: 'condition',
                                field: 'removed',
                                operator: '=',
                                condition: 'B',
                            },
                        ],
                    },
                ],
            },
        };
        const before = structuredClone(original);
        const { query, changes } = reconcileDataset(
            chartDataset('previous', ['line', 'removed']),
            chartDataset('next', ['line']),
            original,
            provider,
            false,
        );
        expect(query.filterExpression).toBeUndefined();
        expect(query.selectedFilters[0].field.measure).toBe('next');
        expect(changes).toMatchObject({
            advancedRemoved: true,
            removedFilters: ['removed'],
        });
        expect(original).toEqual(before);
    });

    it('checks saved numeric metadata when the old schema is still pending', () => {
        const { query, changes } = reconcileDataset(
            undefined,
            chartDataset('next', [], ['speed', 'line']),
            {
                fields: [
                    { runtimeName: 'speed', selected: true, numeric: true },
                    selectedDimension('line'),
                ],
                selectedFilters: [],
            },
            provider,
            false,
        );
        expect(query.fields.map(field => field.runtimeName)).toEqual(['speed']);
        expect(changes.removedFields).toEqual(['line']);
    });
});
