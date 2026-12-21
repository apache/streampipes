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

import {
    FilterExpressionCondition,
    FilterExpressionGroup,
    SelectedFilter,
} from '../model/datalake/data-lake-query-config.model';

export function hasFilterValue(value: unknown): boolean {
    return value != null && value !== '';
}

export function isCompleteFilter(filter: SelectedFilter): boolean {
    return (
        !!filter.field?.runtimeName &&
        !!filter.operator &&
        hasFilterValue(filter.value)
    );
}

// The compact filter syntax quotes numeric-looking strings to preserve leading zeroes.
export function filterInputValue(value: unknown): string {
    return String(value ?? '').replace(/^"(.*)"$/, '$1');
}

export function encodeFilterValue(value: string, numeric: boolean): string {
    return !numeric && value !== '' && !Number.isNaN(Number(value))
        ? '"' + value + '"'
        : value;
}

export function normalizeConditionValue(value: unknown): unknown {
    if (typeof value !== 'string') return value;
    if (value.length >= 2 && value.startsWith('"') && value.endsWith('"'))
        return filterInputValue(value);
    if (value.toLowerCase() === 'true') return true;
    if (value.toLowerCase() === 'false') return false;
    return value !== '' && !Number.isNaN(Number(value)) ? Number(value) : value;
}

// Keep same-operator chains flat for editing. Mixed chains are left-associative.
export function buildFilterExpression(
    filters: SelectedFilter[],
): FilterExpressionGroup | undefined {
    const rows = filters.filter(isCompleteFilter);
    if (!rows.length) return undefined;
    const children = rows.map((row): FilterExpressionCondition => ({
        type: 'condition',
        field: row.field.runtimeName,
        operator: row.operator,
        condition: row.value,
    }));
    const operator = rows[1]?.chainingOperator ?? 'AND';
    if (
        rows.every(
            (row, i) => i === 0 || (row.chainingOperator ?? 'AND') === operator,
        )
    ) {
        return { type: 'group', operator, children };
    }
    let expression: FilterExpressionGroup = {
        type: 'group',
        operator,
        children: children.slice(0, 2),
    };
    for (let i = 2; i < children.length; i++) {
        expression = {
            type: 'group',
            operator: rows[i].chainingOperator ?? 'AND',
            children: [expression, children[i]],
        };
    }
    return expression;
}
