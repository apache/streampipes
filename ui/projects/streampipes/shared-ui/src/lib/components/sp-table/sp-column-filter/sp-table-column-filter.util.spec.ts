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
import { SpTableColumnFilter } from '../sp-table.model';
import {
    createColumnFilter,
    columnFilterOperators,
    isColumnFilterActive,
    matchesColumnFilter,
    normalizeNumber,
    sanitizeColumnFilter,
} from './sp-table-column-filter.util';

const NOW = new Date(2026, 10, 12, 8, 0).getTime();
const DAY = 24 * 60 * 60 * 1000;

function filter(change: Partial<SpTableColumnFilter>): SpTableColumnFilter {
    return {
        operator: 'contains',
        value: '',
        valueTo: '',
        values: [],
        ...change,
    };
}

describe('sp-table column filter util', () => {
    it('ignores malformed stored asset values even before the catalog loads', () => {
        const saved = {
            operator: 'is',
            version: 1,
            context: {
                site: 'north',
                asset: ['a', null, '', 'a'],
                label: [42],
            },
        };
        expect(
            sanitizeColumnFilter({ type: 'assetContext' }, saved)?.context,
        ).toEqual({ asset: ['a'] });
    });

    it('creates a text filter with the contains operator', () => {
        expect(createColumnFilter('text')).toEqual(filter({}));
    });

    it('ignores filters without a value', () => {
        expect(isColumnFilterActive('text', filter({ value: ' ' }))).toBe(
            false,
        );
        expect(isColumnFilterActive('enum', filter({ operator: 'is' }))).toBe(
            false,
        );
        expect(
            isColumnFilterActive('date', filter({ operator: 'before' })),
        ).toBe(false);
        expect(
            isColumnFilterActive('number', filter({ operator: 'atLeast' })),
        ).toBe(false);
    });

    it('treats operators without a value as active', () => {
        expect(
            isColumnFilterActive('text', filter({ operator: 'empty' })),
        ).toBe(true);
        expect(
            isColumnFilterActive('date', filter({ operator: 'last7d' })),
        ).toBe(true);
    });

    it('compares text ignoring case', () => {
        const name = 'Press 01 Flowrate';
        expect(
            matchesColumnFilter('text', filter({ value: 'press' }), name),
        ).toBe(true);
        expect(
            matchesColumnFilter(
                'text',
                filter({ operator: 'notContains', value: 'press' }),
                name,
            ),
        ).toBe(false);
        expect(
            matchesColumnFilter(
                'text',
                filter({ operator: 'startsWith', value: 'flow' }),
                name,
            ),
        ).toBe(false);
        expect(
            matchesColumnFilter(
                'text',
                filter({ operator: 'equals', value: 'press 01 flowrate' }),
                name,
            ),
        ).toBe(true);
        expect(
            matchesColumnFilter('text', filter({ operator: 'empty' }), []),
        ).toBe(true);
    });

    it('matches enum rows with one of the selected values', () => {
        const running = filter({ operator: 'is', values: ['Running'] });
        expect(matchesColumnFilter('enum', running, 'Running')).toBe(true);
        expect(matchesColumnFilter('enum', running, 'Stopped')).toBe(false);
    });

    it('matches rows with several values if one of them is selected', () => {
        const line = filter({ operator: 'is', values: ['Press Line'] });
        expect(
            matchesColumnFilter('enum', line, ['Plant A', 'Press Line']),
        ).toBe(true);
        expect(matchesColumnFilter('enum', line, ['Plant A'])).toBe(false);
        expect(matchesColumnFilter('enum', line, [])).toBe(false);
    });

    it('starts date filters with any time, which filters nothing', () => {
        const anyTime = createColumnFilter('date');
        expect(anyTime.operator).toBe('anyTime');
        expect(isColumnFilterActive('date', anyTime)).toBe(false);
    });

    it('normalizes typed numbers', () => {
        expect(normalizeNumber('02')).toBe('2');
        expect(normalizeNumber('-5')).toBe('0');
        expect(normalizeNumber('')).toBe('');
    });

    it('counts date presets back from now', () => {
        const last7d = filter({ operator: 'last7d' });
        expect(matchesColumnFilter('date', last7d, NOW - 2 * DAY, NOW)).toBe(
            true,
        );
        expect(matchesColumnFilter('date', last7d, NOW - 8 * DAY, NOW)).toBe(
            false,
        );
        expect(
            matchesColumnFilter(
                'date',
                filter({ operator: 'olderThan30d' }),
                NOW - 31 * DAY,
                NOW,
            ),
        ).toBe(true);
    });

    it('never matches rows without a date', () => {
        expect(
            matchesColumnFilter(
                'date',
                filter({ operator: 'olderThan30d' }),
                0,
            ),
        ).toBe(false);
        expect(
            matchesColumnFilter('date', filter({ operator: 'last24h' }), null),
        ).toBe(false);
    });

    it('includes both days of a date range', () => {
        const between = filter({
            operator: 'between',
            value: '2026-11-01',
            valueTo: '2026-11-03',
        });
        const at = (day: number, hour: number) =>
            new Date(2026, 10, day, hour).getTime();
        expect(matchesColumnFilter('date', between, at(1, 0))).toBe(true);
        expect(matchesColumnFilter('date', between, at(3, 23))).toBe(true);
        expect(matchesColumnFilter('date', between, at(4, 0))).toBe(false);
    });

    it('uses one bound of an open number range', () => {
        const atLeast = filter({ operator: 'between', value: '100' });
        expect(matchesColumnFilter('number', atLeast, 226)).toBe(true);
        expect(matchesColumnFilter('number', atLeast, 34)).toBe(false);
        expect(
            matchesColumnFilter(
                'number',
                filter({ operator: 'equals', value: '0' }),
                0,
            ),
        ).toBe(true);
    });

    it('offers "Is empty" only for columns that allow empty values', () => {
        const operators = (allowEmpty?: boolean) =>
            columnFilterOperators({ type: 'text', allowEmpty }).map(
                option => option.operator,
            );
        expect(operators()).not.toContain('empty');
        expect(operators(true)).toContain('empty');
        expect(
            sanitizeColumnFilter({ type: 'text' }, { operator: 'empty' }),
        ).toBe(undefined);
    });

    it('drops stored filters that do not fit the column type', () => {
        expect(
            sanitizeColumnFilter({ type: 'enum' }, { operator: 'contains' }),
        ).toBe(undefined);
        expect(sanitizeColumnFilter({ type: 'text' }, 'contains')).toBe(
            undefined,
        );
        expect(
            sanitizeColumnFilter(
                { type: 'enum' },
                {
                    operator: 'is',
                    values: ['Running', 3],
                },
            ),
        ).toEqual(filter({ operator: 'is', values: ['Running'] }));
    });
});
