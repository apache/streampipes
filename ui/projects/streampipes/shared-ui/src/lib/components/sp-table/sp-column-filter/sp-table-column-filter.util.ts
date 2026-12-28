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
    activeSelection,
    readAssetSelection,
} from '../../asset-browser/asset-context-index';
import { _ } from '@ngx-translate/core';
import {
    SpTableColumnFilter,
    SpTableColumnFilterConfig,
    SpTableColumnFilterOperator,
    SpTableColumnFilterType,
    SpTableColumnFilterValue,
} from '../sp-table.model';

export interface SpTableColumnFilterOperatorOption {
    operator: SpTableColumnFilterOperator;
    /** Translation key shown in the condition dropdown and the chip. */
    label: string;
}

const DAY_MS = 24 * 60 * 60 * 1000;
const DATE_PRESETS: SpTableColumnFilterOperator[] = [
    'last24h',
    'last7d',
    'last30d',
    'olderThan30d',
];
// Chips of these operators show only the selected values or the range.
const VALUE_ONLY_OPERATORS: SpTableColumnFilterOperator[] = [
    'is',
    'anyTime',
    'between',
];
const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/;

type ColumnFilterKind = Pick<SpTableColumnFilterConfig, 'type' | 'allowEmpty'>;

export const COLUMN_FILTER_OPERATORS: Record<
    SpTableColumnFilterType,
    SpTableColumnFilterOperatorOption[]
> = {
    text: [
        {
            operator: 'contains',
            label: _('Contains'),
        },
        {
            operator: 'notContains',
            label: _('Does not contain'),
        },
        {
            operator: 'startsWith',
            label: _('Starts with'),
        },
        { operator: 'equals', label: _('Equals') },
        { operator: 'empty', label: _('Is empty') },
    ],
    // Enum columns only offer the value list, so the operator is never shown.
    assetContext: [{ operator: 'is', label: '' }],
    enum: [{ operator: 'is', label: '' }],
    date: [
        { operator: 'anyTime', label: _('Any time') },
        {
            operator: 'last24h',
            label: _('In the last 24 hours'),
        },
        {
            operator: 'last7d',
            label: _('In the last 7 days'),
        },
        {
            operator: 'last30d',
            label: _('In the last 30 days'),
        },
        {
            operator: 'olderThan30d',
            label: _('More than 30 days ago'),
        },
        { operator: 'before', label: _('Before') },
        {
            operator: 'onOrAfter',
            label: _('On or after'),
        },
        { operator: 'between', label: _('Between') },
    ],
    number: [
        { operator: 'atLeast', label: _('At least') },
        { operator: 'atMost', label: _('At most') },
        { operator: 'equals', label: _('Equals') },
        { operator: 'between', label: _('Between') },
    ],
};

/** Creates an empty filter with the first operator of the column type. */
export function createColumnFilter(
    type: SpTableColumnFilterType,
): SpTableColumnFilter {
    return {
        operator: COLUMN_FILTER_OPERATORS[type][0].operator,
        value: '',
        valueTo: '',
        values: [],
    };
}

/** Returns the chip text (translation key) of an operator. */
export function operatorChipLabel(
    type: SpTableColumnFilterType,
    operator: SpTableColumnFilterOperator,
): string {
    if (VALUE_ONLY_OPERATORS.includes(operator)) {
        return '';
    }
    return (
        COLUMN_FILTER_OPERATORS[type].find(o => o.operator === operator)
            ?.label ?? ''
    );
}

/** Turns typed numbers like "02" into "2" and keeps them non-negative. */
export function normalizeNumber(value: string): string {
    if (!isNumber(value)) {
        return value.trim();
    }
    return String(Math.max(0, Number(value)));
}

export function isDatePreset(operator: SpTableColumnFilterOperator): boolean {
    return DATE_PRESETS.includes(operator);
}

/** Tells whether a filter restricts the rows, so half-filled filters are ignored. */
export function isColumnFilterActive(
    type: SpTableColumnFilterType,
    filter: SpTableColumnFilter | undefined,
): boolean {
    if (!filter) {
        return false;
    }
    switch (type) {
        case 'text':
            return filter.operator === 'empty' || filter.value.trim() !== '';
        case 'assetContext':
            return activeSelection(filter.context) || filter.values.length > 0;
        case 'enum':
            return filter.values.length > 0;
        case 'date':
            if (filter.operator === 'anyTime') {
                return false;
            }
            if (isDatePreset(filter.operator)) {
                return true;
            }
            if (filter.operator === 'between') {
                return isIsoDate(filter.value) || isIsoDate(filter.valueTo);
            }
            return isIsoDate(filter.value);
        case 'number':
            if (filter.operator === 'between') {
                return isNumber(filter.value) || isNumber(filter.valueTo);
            }
            return isNumber(filter.value);
    }
    return false;
}

/** Checks a row value against an active filter. */
export function matchesColumnFilter(
    type: SpTableColumnFilterType,
    filter: SpTableColumnFilter,
    value: SpTableColumnFilterValue,
    now = Date.now(),
): boolean {
    switch (type) {
        case 'text':
            return matchesText(filter, value);
        case 'enum':
            // A row with several values matches if any of them is selected.
            return toValueList(value).some(item =>
                filter.values.includes(item),
            );
        case 'date':
            return matchesDate(filter, value, now);
        case 'number':
            return matchesNumber(filter, value);
    }
    return true;
}

/** Turns a row value into the list of values that a value list counts. */
export function toValueList(value: SpTableColumnFilterValue): string[] {
    if (Array.isArray(value)) {
        return value;
    }
    if (value === null || value === undefined || value === '') {
        return [];
    }
    return [String(value)];
}

/**
 * Reads a filter restored from local storage. Returns undefined if it does
 * not fit the column type any more.
 */
export function sanitizeColumnFilter(
    config: ColumnFilterKind,
    raw: unknown,
): SpTableColumnFilter | undefined {
    if (!raw || typeof raw !== 'object') {
        return undefined;
    }
    const stored = raw as Partial<Record<keyof SpTableColumnFilter, unknown>>;
    const operator = columnFilterOperators(config).find(
        o => o.operator === stored.operator,
    )?.operator;
    if (!operator) {
        return undefined;
    }
    const filter: SpTableColumnFilter = {
        operator,
        value: typeof stored.value === 'string' ? stored.value : '',
        valueTo: typeof stored.valueTo === 'string' ? stored.valueTo : '',
        values: Array.isArray(stored.values)
            ? stored.values.filter(v => typeof v === 'string')
            : [],
    };
    if (config.type === 'assetContext' && stored.version === 1) {
        filter.version = 1;
        filter.context = readAssetSelection(stored.context);
        filter.values = [];
    }
    return isColumnFilterActive(config.type, filter) ? filter : undefined;
}

/** Lists the conditions of a column, with "Is empty" only where values can be missing. */
export function columnFilterOperators(
    config: ColumnFilterKind,
): SpTableColumnFilterOperatorOption[] {
    return COLUMN_FILTER_OPERATORS[config.type].filter(
        option => option.operator !== 'empty' || config.allowEmpty,
    );
}

/** Returns the local midnight of an ISO date (yyyy-MM-dd). */
export function startOfDay(isoDate: string): number {
    const [, year, month, day] = ISO_DATE.exec(isoDate).map(Number);
    return new Date(year, month - 1, day).getTime();
}

function matchesText(
    filter: SpTableColumnFilter,
    value: SpTableColumnFilterValue,
): boolean {
    const text = toValueList(value).join(', ').toLocaleLowerCase();
    const query = filter.value.trim().toLocaleLowerCase();
    switch (filter.operator) {
        case 'notContains':
            return !text.includes(query);
        case 'startsWith':
            return text.startsWith(query);
        case 'equals':
            return text === query;
        case 'empty':
            return text.trim() === '';
        default:
            return text.includes(query);
    }
}

function matchesDate(
    filter: SpTableColumnFilter,
    value: SpTableColumnFilterValue,
    now: number,
): boolean {
    const time = toTimestamp(value);
    // Rows without a date (null, 0) never match a date filter.
    if (time === undefined) {
        return false;
    }
    switch (filter.operator) {
        case 'last24h':
            return time >= now - DAY_MS;
        case 'last7d':
            return time >= now - 7 * DAY_MS;
        case 'last30d':
            return time >= now - 30 * DAY_MS;
        case 'olderThan30d':
            return time < now - 30 * DAY_MS;
        case 'before':
            return time < startOfDay(filter.value);
        case 'onOrAfter':
            return time >= startOfDay(filter.value);
        default:
            return (
                (!isIsoDate(filter.value) ||
                    time >= startOfDay(filter.value)) &&
                (!isIsoDate(filter.valueTo) ||
                    time < startOfDay(filter.valueTo) + DAY_MS)
            );
    }
}

function matchesNumber(
    filter: SpTableColumnFilter,
    value: SpTableColumnFilterValue,
): boolean {
    const number = Number(value ?? 0);
    const bound = Number(filter.value);
    switch (filter.operator) {
        case 'atMost':
            return number <= bound;
        case 'equals':
            return number === bound;
        case 'between':
            return (
                (!isNumber(filter.value) || number >= bound) &&
                (!isNumber(filter.valueTo) || number <= Number(filter.valueTo))
            );
        default:
            return number >= bound;
    }
}

function toTimestamp(value: SpTableColumnFilterValue): number | undefined {
    if (typeof value === 'number') {
        return value > 0 ? value : undefined;
    }
    if (typeof value === 'string' && value) {
        const time = Date.parse(value);
        return Number.isNaN(time) ? undefined : time;
    }
    return undefined;
}

function isIsoDate(value: string): boolean {
    return ISO_DATE.test(value);
}

function isNumber(value: string): boolean {
    return value.trim() !== '' && Number.isFinite(Number(value));
}
