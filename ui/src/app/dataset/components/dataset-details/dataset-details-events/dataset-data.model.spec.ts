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
import { DatasetMetadata, SpQueryResult } from '@streampipes/platform-services';
import {
    DataColumn,
    buildDataColumns,
    filterOperators,
    isFilterComplete,
    mergeOlderRows,
    parseCellInput,
    rowId,
    toDataRows,
    toFilterCondition,
} from './dataset-data.model';

const XSD = 'http://www.w3.org/2001/XMLSchema#';

function property(name: string, type: string, scope: string) {
    return {
        '@class': 'org.apache.streampipes.model.schema.EventPropertyPrimitive',
        'runtimeName': name,
        'runtimeType': XSD + type,
        'propertyScope': scope,
    };
}

function dataset(): DatasetMetadata {
    return {
        timestampField: 's0::timestamp',
        eventSchema: {
            eventProperties: [
                property('timestamp', 'long', 'HEADER_PROPERTY'),
                property('temp', 'float', 'MEASUREMENT_PROPERTY'),
                property('machine', 'string', 'DIMENSION_PROPERTY'),
                property('state', 'string', 'MEASUREMENT_PROPERTY'),
                property('count', 'integer', 'MEASUREMENT_PROPERTY'),
                {
                    '@class':
                        'org.apache.streampipes.model.schema.EventPropertyNested',
                    'runtimeName': 'nested',
                    'propertyScope': 'MEASUREMENT_PROPERTY',
                },
            ],
        },
    } as unknown as DatasetMetadata;
}

function column(columns: DataColumn[], name: string): DataColumn {
    return columns.find(candidate => candidate.name === name);
}

describe('dataset data model', () => {
    const columns = buildDataColumns(dataset());

    it('orders columns as time, dimensions, measurements and drops the timestamp property', () => {
        expect(columns.map(c => c.name)).toEqual([
            'time',
            'machine',
            'temp',
            'state',
            'count',
            'nested',
        ]);
    });

    it('allows editing only primitive measurement columns', () => {
        expect(columns.filter(c => c.editable).map(c => c.name)).toEqual([
            'temp',
            'state',
            'count',
        ]);
    });

    it('allows replacing text only in dimensions and string columns', () => {
        expect(columns.filter(c => c.replaceable).map(c => c.name)).toEqual([
            'machine',
            'state',
        ]);
    });

    it('derives the row identity from timestamp and dimensions', () => {
        const result = {
            headers: ['time', 'temp', 'machine', 'state', 'count'],
            allDataSeries: [
                {
                    rows: [
                        [2000, 1.5, 'm1', 'run', 3],
                        ['1970-01-01T00:00:01Z', 2.5, '', null, null],
                    ],
                },
            ],
        } as unknown as SpQueryResult;

        const rows = toDataRows(result, columns);

        expect(rows[0].key).toEqual({
            timestamp: 2000,
            dimensions: { machine: 'm1' },
        });
        expect(rows[0].values['temp']).toBe(1.5);
        // An absent dimension is part of the identity as null.
        expect(rows[1].key).toEqual({
            timestamp: 1000,
            dimensions: { machine: null },
        });
        expect(rows[1].values['state']).toBeNull();
        expect(rows[0].id).not.toEqual(rows[1].id);
    });

    it('gives the same id to the same key regardless of dimension order', () => {
        expect(
            rowId({ timestamp: 1, dimensions: { a: 'x', b: null } }),
        ).toEqual(rowId({ timestamp: 1, dimensions: { b: null, a: 'x' } }));
        expect(rowId({ timestamp: 1, dimensions: { a: 'x' } })).not.toEqual(
            rowId({ timestamp: 1, dimensions: { a: 'y' } }),
        );
    });

    it('skips rows that are already loaded when paging', () => {
        const row = (timestamp: number, machine: string) => {
            const key = { timestamp, dimensions: { machine } };
            return { id: rowId(key), key, values: {} };
        };
        const merged = mergeOlderRows(
            [row(3, 'a'), row(2, 'a')],
            [row(2, 'a'), row(2, 'b'), row(1, 'a')],
        );
        expect(merged.map(r => r.id)).toEqual([
            row(3, 'a').id,
            row(2, 'a').id,
            row(2, 'b').id,
            row(1, 'a').id,
        ]);
    });

    it('parses cell input by column type', () => {
        const temp = column(columns, 'temp');
        const count = column(columns, 'count');
        const state = column(columns, 'state');
        expect(parseCellInput(temp, ' 21.5 ')).toEqual({
            valid: true,
            value: 21.5,
        });
        expect(parseCellInput(temp, 'warm').valid).toBe(false);
        expect(parseCellInput(temp, '').valid).toBe(false);
        expect(parseCellInput(count, '7')).toEqual({ valid: true, value: 7 });
        expect(parseCellInput(count, '7.5').valid).toBe(false);
        expect(parseCellInput(state, '')).toEqual({ valid: true, value: '' });
        expect(parseCellInput({ ...state, type: 'boolean' }, 'true')).toEqual({
            valid: true,
            value: true,
        });
        expect(parseCellInput({ ...state, type: 'boolean' }, 'yes').valid).toBe(
            false,
        );
    });

    it('offers comparison operators only for numbers', () => {
        expect(filterOperators(column(columns, 'temp'))).toContain('<');
        expect(filterOperators(column(columns, 'machine'))).toEqual([
            '=',
            '!=',
            'contains',
        ]);
    });

    it('compares text as text and numbers as numbers', () => {
        expect(
            toFilterCondition(
                { column: 'machine', operator: '=', value: '42' },
                column(columns, 'machine'),
            ).condition,
        ).toBe('"42"');
        expect(
            toFilterCondition(
                { column: 'temp', operator: '>', value: '42' },
                column(columns, 'temp'),
            ).condition,
        ).toBe(42);
    });

    it('compares text that reads like a boolean as text', () => {
        const equal = toFilterCondition(
            { column: 'state', operator: '=', value: 'True' },
            column(columns, 'state'),
        );
        expect(equal.operator).toBe('=~');
        expect(equal.condition).toBe('^True$');
        const unequal = toFilterCondition(
            { column: 'machine', operator: '!=', value: 'false' },
            column(columns, 'machine'),
        );
        expect(unequal.operator).toBe('!~');
        expect(unequal.condition).toBe('^false$');
        expect(
            toFilterCondition(
                { column: 'state', operator: 'contains', value: 'TRUE' },
                column(columns, 'state'),
            ).condition,
        ).toBe('(TRUE)');
        // Only the whole value is read as a boolean by the server.
        expect(
            toFilterCondition(
                { column: 'state', operator: '=', value: 'true story' },
                column(columns, 'state'),
            ).condition,
        ).toBe('true story');
    });

    it('only hides the property that is the timestamp', () => {
        const withStamp = dataset();
        withStamp.eventSchema.eventProperties.push(
            property('stamp', 'string', 'MEASUREMENT_PROPERTY') as any,
        );
        const names = buildDataColumns(withStamp).map(c => c.name);
        expect(names).toContain('stamp');
        expect(names).not.toContain('timestamp');
        const plainName = dataset();
        plainName.timestampField = 'timestamp';
        expect(buildDataColumns(plainName).map(c => c.name)).not.toContain(
            'timestamp',
        );
    });

    it('matches "contains" literally', () => {
        const condition = toFilterCondition(
            { column: 'state', operator: 'contains', value: 'a.b(c)' },
            column(columns, 'state'),
        );
        expect(condition.operator).toBe('=~');
        expect(condition.condition).toBe('a\\.b\\(c\\)');
    });

    it('ignores incomplete filters', () => {
        const temp = column(columns, 'temp');
        expect(
            isFilterComplete(
                { column: 'temp', operator: '>', value: '' },
                temp,
            ),
        ).toBe(false);
        expect(
            isFilterComplete(
                { column: 'temp', operator: '>', value: 'x' },
                temp,
            ),
        ).toBe(false);
        expect(
            isFilterComplete(
                { column: 'temp', operator: '>', value: '5' },
                temp,
            ),
        ).toBe(true);
        expect(
            isFilterComplete(
                { column: 'gone', operator: '=', value: '5' },
                undefined,
            ),
        ).toBe(false);
    });
});
