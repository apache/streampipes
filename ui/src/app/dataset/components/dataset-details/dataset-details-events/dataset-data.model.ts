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
    DataType,
    DatasetMetadata,
    DatasetRowKey,
    FilterExpressionCondition,
    SpQueryResult,
} from '@streampipes/platform-services';

export const TIME_COLUMN = 'time';

export type DataColumnKind = 'time' | 'dimension' | 'measurement';
export type DataColumnType = 'string' | 'integer' | 'float' | 'boolean';
export type DataCellValue = string | number | boolean | null;

export interface DataColumn {
    name: string;
    kind: DataColumnKind;
    type: DataColumnType;
    /** Single values can be overwritten: primitive measurement columns. */
    editable: boolean;
    /** Text can be searched and replaced: dimensions and string columns. */
    replaceable: boolean;
}

export interface DataRow {
    /** Stable identity within the table, derived from the key. */
    id: string;
    key: DatasetRowKey;
    values: Record<string, DataCellValue>;
}

export type DataFilterOperator =
    '=' | '!=' | '<' | '<=' | '>' | '>=' | 'contains';

export interface DataFilter {
    column: string;
    operator: DataFilterOperator;
    value: string;
}

export function emptyDataFilter(): DataFilter {
    return { column: '', operator: '=', value: '' };
}

export type CellInputResult =
    { valid: true; value: string | number | boolean } | { valid: false };

/**
 * The columns of the data table: time first, then dimensions, then
 * measurements. The timestamp property of the schema is represented by the
 * time column.
 */
export function buildDataColumns(dataset: DatasetMetadata): DataColumn[] {
    const dimensions: DataColumn[] = [];
    const measurements: DataColumn[] = [];
    // The timestamp field is a runtime name or a selector such as s0::timestamp.
    const timestampName = dataset.timestampField?.split('::').pop();
    for (const property of dataset.eventSchema?.eventProperties ?? []) {
        const name = property.runtimeName;
        if (!name || name === timestampName) {
            continue;
        }
        const primitive = (property['@class'] ?? '').endsWith(
            'EventPropertyPrimitive',
        );
        const type = toColumnType((property as any).runtimeType);
        if (primitive && property.propertyScope === 'DIMENSION_PROPERTY') {
            dimensions.push({
                name,
                kind: 'dimension',
                type: 'string',
                editable: false,
                replaceable: true,
            });
        } else {
            measurements.push({
                name,
                kind: 'measurement',
                type,
                editable: primitive,
                replaceable: primitive && type === 'string',
            });
        }
    }
    return [
        {
            name: TIME_COLUMN,
            kind: 'time',
            type: 'integer',
            editable: false,
            replaceable: false,
        },
        ...dimensions,
        ...measurements,
    ];
}

function toColumnType(runtimeType: string | undefined): DataColumnType {
    if (DataType.isIntegerType(runtimeType)) {
        return 'integer';
    } else if (DataType.isNumberType(runtimeType)) {
        return 'float';
    } else if (DataType.isBooleanType(runtimeType)) {
        return 'boolean';
    }
    return 'string';
}

/** Maps a query result to table rows with their storage identity. */
export function toDataRows(
    result: SpQueryResult,
    columns: DataColumn[],
): DataRow[] {
    const headers = result?.headers ?? [];
    const timeIndex = headers.indexOf(TIME_COLUMN);
    if (timeIndex < 0) {
        return [];
    }
    const rows: DataRow[] = [];
    for (const series of result.allDataSeries ?? []) {
        for (const cells of series.rows ?? []) {
            const timestamp = toEpochMillis(cells[timeIndex]);
            if (timestamp === null) {
                continue;
            }
            const values: Record<string, DataCellValue> = {
                [TIME_COLUMN]: timestamp,
            };
            const dimensions: Record<string, string | null> = {};
            for (const column of columns) {
                if (column.kind === 'time') {
                    continue;
                }
                const index = headers.indexOf(column.name);
                const value =
                    index >= 0
                        ? cells[index]
                        : (series.tags?.[column.name] ?? null);
                values[column.name] = isEmpty(value)
                    ? null
                    : (value as DataCellValue);
                if (column.kind === 'dimension') {
                    dimensions[column.name] = isEmpty(value)
                        ? null
                        : String(value);
                }
            }
            const key = { timestamp, dimensions };
            rows.push({ id: rowId(key), key, values });
        }
    }
    return rows;
}

export function rowId(key: DatasetRowKey): string {
    const dimensions = Object.keys(key.dimensions)
        .sort()
        .map(name => [name, key.dimensions[name]]);
    return `${key.timestamp}|${JSON.stringify(dimensions)}`;
}

function toEpochMillis(value: unknown): number | null {
    if (typeof value === 'number') {
        return Number.isFinite(value) ? Math.trunc(value) : null;
    }
    if (typeof value === 'string' && value !== '') {
        const millis = /^-?\d+$/.test(value)
            ? Number(value)
            : new Date(value).getTime();
        return Number.isNaN(millis) ? null : millis;
    }
    return null;
}

function isEmpty(value: unknown): boolean {
    return value === null || value === undefined || value === '';
}

/** Appends older rows, skipping rows that are already in the table. */
export function mergeOlderRows(
    existing: DataRow[],
    older: DataRow[],
): DataRow[] {
    const known = new Set(existing.map(row => row.id));
    return [...existing, ...older.filter(row => !known.has(row.id))];
}

/**
 * Converts the text of an edited cell to a value of the column type. An
 * empty text is only a value for string columns.
 */
export function parseCellInput(
    column: DataColumn,
    text: string,
): CellInputResult {
    if (column.type === 'string') {
        return { valid: true, value: text };
    }
    const trimmed = text.trim();
    if (column.type === 'boolean') {
        return trimmed === 'true' || trimmed === 'false'
            ? { valid: true, value: trimmed === 'true' }
            : { valid: false };
    }
    if (trimmed === '' || !/^-?(\d+\.?\d*|\.\d+)(e[+-]?\d+)?$/i.test(trimmed)) {
        return { valid: false };
    }
    const value = Number(trimmed);
    if (
        !Number.isFinite(value) ||
        (column.type === 'integer' && !Number.isSafeInteger(value))
    ) {
        return { valid: false };
    }
    return { valid: true, value };
}

export function filterOperators(column: DataColumn): DataFilterOperator[] {
    if (column.kind === 'dimension' || column.type === 'string') {
        return ['=', '!=', 'contains'];
    } else if (column.type === 'boolean') {
        return ['=', '!='];
    }
    return ['=', '!=', '<', '<=', '>', '>='];
}

/**
 * Builds the query condition of a column filter. Text is always compared as
 * text, also when it looks like a number or a boolean, and "contains" matches
 * the text literally.
 */
export function toFilterCondition(
    filter: DataFilter,
    column: DataColumn,
): FilterExpressionCondition {
    const text = column.kind === 'dimension' || column.type === 'string';
    // The server reads a bare number as a number; quotes keep it text.
    const asText = (value: string) =>
        /^-?\d+(\.\d+)?$/.test(value.trim()) ? `"${value}"` : value;
    // The server reads true and false as a boolean, and quotes do not prevent
    // that. An expression is always text.
    const booleanWord = /^(true|false)$/i.test(filter.value);
    const literal = filter.value.replace(/[\\.+*?()|[\]{}^$]/g, '\\$&');
    if (filter.operator === 'contains') {
        return {
            type: 'condition',
            field: column.name,
            operator: '=~',
            condition: booleanWord ? `(${literal})` : asText(literal),
        };
    }
    if (text && booleanWord) {
        return {
            type: 'condition',
            field: column.name,
            operator: filter.operator === '!=' ? '!~' : '=~',
            condition: `^${literal}$`,
        };
    }
    let condition: string | number | boolean = filter.value;
    if (text) {
        condition = asText(filter.value);
    } else if (column.type === 'boolean') {
        condition = filter.value.trim() === 'true';
    } else {
        condition = Number(filter.value);
    }
    return {
        type: 'condition',
        field: column.name,
        operator: filter.operator,
        condition,
    };
}

export function isFilterComplete(
    filter: DataFilter,
    column: DataColumn | undefined,
): boolean {
    if (!column || filter.value === '') {
        return false;
    }
    if (column.kind === 'dimension' || column.type === 'string') {
        return true;
    }
    return column.type === 'boolean'
        ? ['true', 'false'].includes(filter.value.trim())
        : parseCellInput(column, filter.value).valid;
}

export function formatTimestamp(timestamp: number): string {
    const date = new Date(timestamp);
    const pad = (value: number, length = 2) =>
        String(value).padStart(length, '0');
    return (
        `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ` +
        `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}.` +
        pad(date.getMilliseconds(), 3)
    );
}
