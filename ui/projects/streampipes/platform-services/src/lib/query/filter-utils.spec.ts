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
    SelectedFilter,
} from '../model/datalake/data-lake-query-config.model';
import { DatalakeQueryParameterBuilder } from './DatalakeQueryParameterBuilder';
import {
    buildFilterExpression,
    encodeFilterValue,
    filterInputValue,
    isCompleteFilter,
} from './filter-utils';

function row(
    value: unknown,
    chainingOperator: 'AND' | 'OR' = 'AND',
): SelectedFilter {
    return {
        field: { runtimeName: 'id' } as DataExplorerField,
        operator: '=',
        value,
        chainingOperator,
    };
}

describe('Chart filters', () => {
    it('skips drafts and preserves zero and false in the editor and query', () => {
        const rows = [row(''), row(null), row(undefined), row(0), row(false)];
        expect(rows.filter(isCompleteFilter)).toEqual([row(0), row(false)]);
        expect(buildFilterExpression(rows).children).toHaveLength(2);
        expect(
            DatalakeQueryParameterBuilder.create().withFilters(rows).build()
                .filter,
        ).toBe('[id;=;0],[id;=;false]');
    });

    it('encodes the displayed value according to the current field', () => {
        const id = encodeFilterValue('007', false);
        expect(id).toBe('"007"');
        expect(encodeFilterValue(filterInputValue(id), true)).toBe('007');
        expect(encodeFilterValue('', false)).toBe('');
        expect(filterInputValue(false)).toBe('false');
    });

    it('preserves mixed AND/OR order and typed values when converting to advanced filters', () => {
        const rows = [
            row('"007"'),
            row('', 'AND'),
            row('0', 'OR'),
            row('false', 'AND'),
        ];
        const simple = DatalakeQueryParameterBuilder.create()
            .withFilters(rows)
            .build();
        const advanced = DatalakeQueryParameterBuilder.create()
            .withFilterExpression(buildFilterExpression(rows))
            .build();
        expect(simple).toEqual(advanced);
        expect(JSON.parse(simple.filterExpression)).toMatchObject({
            operator: 'AND',
            children: [
                {
                    operator: 'OR',
                    children: [{ condition: '007' }, { condition: 0 }],
                },
                { condition: false },
            ],
        });
    });
});
