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

import { computed, Injectable, signal } from '@angular/core';
import { formatDate } from '@angular/common';
import { _ } from '@ngx-translate/core';
import { Subject } from 'rxjs';
import {
    SpTableColumnFilter,
    SpTableColumnFilterOption,
    SpTableColumnFilterType,
    SpTableColumnFilterValue,
} from '../sp-table.model';
import {
    isColumnFilterActive,
    isDatePreset,
    matchesColumnFilter,
    normalizeNumber,
    operatorChipLabel,
    startOfDay,
    toValueList,
} from './sp-table-column-filter.util';

/** Column filter config with defaults applied by `sp-table`. */
export interface SpTableResolvedColumnFilterConfig<T> {
    columnId: string;
    label: string;
    type: SpTableColumnFilterType;
    value: (row: T) => SpTableColumnFilterValue;
    options: () => SpTableColumnFilterOption[];
    allowEmpty?: boolean;
}

export interface SpTableOpenColumnFilter {
    /** Undefined while the user picks the column to filter. */
    columnId?: string;
    origin: HTMLElement;
}

/** Short description of an active filter, shown in its chip. */
export interface SpTableColumnFilterSummary {
    /** Translation key of the operator, empty when the chip shows only values. */
    operator: string;
    /** Labels (or translation keys) of the first selected values. */
    values: string[];
    hiddenValueCount: number;
    text: string;
}

const SUMMARY_VALUE_LIMIT = 2;

function withoutColumn(
    filters: Record<string, SpTableColumnFilter>,
    columnId: string,
): Record<string, SpTableColumnFilter> {
    return Object.fromEntries(
        Object.entries(filters).filter(([id]) => id !== columnId),
    );
}

/**
 * Holds the column filters of one `sp-table`. The table provides it, so the
 * filter buttons in projected header cells share the state of their table.
 */
@Injectable()
export class SpTableColumnFilterService<T = unknown> {
    readonly configs = signal<SpTableResolvedColumnFilterConfig<T>[]>([]);
    readonly filters = signal<Record<string, SpTableColumnFilter>>({});
    readonly openFilter = signal<SpTableOpenColumnFilter | undefined>(
        undefined,
    );
    /** Bumped by the table when its rows change, so counts refresh. */
    readonly dataVersion = signal(0);

    readonly activeConfigs = computed(() => {
        const filters = this.filters();
        return this.configs().filter(config =>
            isColumnFilterActive(config.type, filters[config.columnId]),
        );
    });

    /** Emits when the user changes a filter. */
    readonly filtersChanged$ = new Subject<void>();

    private rows: () => T[] = () => [];
    private matchesSearch: (row: T) => boolean = () => true;
    private shownRowCount: () => number = () => 0;

    /** Connects the rows, the name search and the result count of the table. */
    connect(
        rows: () => T[],
        matchesSearch: (row: T) => boolean,
        shownRowCount: () => number,
    ): void {
        this.rows = rows;
        this.matchesSearch = matchesSearch;
        this.shownRowCount = shownRowCount;
    }

    /** Counts the rows the table shows with all filters and the search applied. */
    resultCount(): { shown: number; total: number } {
        return { shown: this.shownRowCount(), total: this.rows().length };
    }

    config(columnId: string): SpTableResolvedColumnFilterConfig<T> | undefined {
        return this.configs().find(config => config.columnId === columnId);
    }

    filter(columnId: string): SpTableColumnFilter | undefined {
        return this.filters()[columnId];
    }

    isActive(columnId: string): boolean {
        const config = this.config(columnId);
        return (
            !!config && isColumnFilterActive(config.type, this.filter(columnId))
        );
    }

    hasActiveFilters(): boolean {
        return this.activeConfigs().length > 0;
    }

    setFilter(columnId: string, filter: SpTableColumnFilter): void {
        const config = this.config(columnId);
        if (!config) {
            return;
        }
        const current = this.filters()[columnId];
        const next = isColumnFilterActive(config.type, filter)
            ? filter
            : undefined;
        // Closing an unchanged panel must not count as a filter change.
        if (JSON.stringify(current) === JSON.stringify(next)) {
            return;
        }
        const others = withoutColumn(this.filters(), columnId);
        this.filters.set(next ? { ...others, [columnId]: next } : others);
        this.filtersChanged$.next();
    }

    clearFilter(columnId: string): void {
        if (!(columnId in this.filters())) {
            return;
        }
        this.filters.set(withoutColumn(this.filters(), columnId));
        this.filtersChanged$.next();
    }

    clearAll(): void {
        if (!Object.keys(this.filters()).length) {
            return;
        }
        this.filters.set({});
        this.filtersChanged$.next();
    }

    /** Replaces all filters without notifying, e.g. when restoring them. */
    restore(filters: Record<string, SpTableColumnFilter>): void {
        this.filters.set(filters);
    }

    /** Checks a row against all active filters, optionally skipping one column. */
    matches(row: T, exceptColumnId?: string): boolean {
        return this.activeConfigs().every(
            config =>
                config.columnId === exceptColumnId ||
                matchesColumnFilter(
                    config.type,
                    this.filters()[config.columnId],
                    config.value(row),
                ),
        );
    }

    /** Lists the values offered for an enum column, keeping selected ones. */
    options(columnId: string): SpTableColumnFilterOption[] {
        const config = this.config(columnId);
        if (!config) {
            return [];
        }
        const options = config.options();
        const known = new Set(options.map(option => option.value));
        const missing = (this.filter(columnId)?.values ?? [])
            .filter(value => !known.has(value))
            .map(value => ({ value, label: value }));
        return [...options, ...missing];
    }

    /**
     * Counts the rows per value that the search and the other filters
     * leave, so the value list shows what a selection would return.
     */
    countValues(columnId: string): Map<string, number> {
        const counts = new Map<string, number>();
        const config = this.config(columnId);
        if (!config) {
            return counts;
        }
        this.rows()
            .filter(
                row => this.matchesSearch(row) && this.matches(row, columnId),
            )
            .forEach(row =>
                new Set(toValueList(config.value(row))).forEach(value =>
                    counts.set(value, (counts.get(value) ?? 0) + 1),
                ),
            );
        return counts;
    }

    summary(columnId: string): SpTableColumnFilterSummary | undefined {
        const config = this.config(columnId);
        const filter = this.filter(columnId);
        if (!config || !isColumnFilterActive(config.type, filter)) {
            return undefined;
        }
        const summary: SpTableColumnFilterSummary = {
            operator: operatorChipLabel(config.type, filter.operator),
            values: [],
            hiddenValueCount: 0,
            text: '',
        };
        if (config.type === 'enum') {
            const labels = new Map(
                this.options(columnId).map(option => [
                    option.value,
                    option.label,
                ]),
            );
            summary.values = filter.values
                .slice(0, SUMMARY_VALUE_LIMIT)
                .map(value => labels.get(value) ?? value);
            summary.hiddenValueCount = Math.max(
                0,
                filter.values.length - SUMMARY_VALUE_LIMIT,
            );
        } else if (config.type === 'text') {
            summary.text =
                filter.operator === 'empty' ? '' : `"${filter.value.trim()}"`;
        } else if (config.type === 'date' && !isDatePreset(filter.operator)) {
            this.describeRange(
                summary,
                filter,
                _('On or after'),
                _('Until'),
                value => formatDate(startOfDay(value), 'dd.MM.yyyy', 'en-US'),
            );
        } else if (config.type === 'number') {
            this.describeRange(
                summary,
                filter,
                _('At least'),
                _('At most'),
                normalizeNumber,
            );
        }
        return summary;
    }

    open(columnId: string | undefined, origin: HTMLElement): void {
        this.openFilter.set({ columnId, origin });
    }

    close(): void {
        this.openFilter.set(undefined);
    }

    isOpen(columnId: string): boolean {
        return this.openFilter()?.columnId === columnId;
    }

    /**
     * Describes a single bound or a range. An open range reads like the
     * matching single-bound condition, e.g. "at least 100".
     */
    private describeRange(
        summary: SpTableColumnFilterSummary,
        filter: SpTableColumnFilter,
        fromLabel: string,
        toLabel: string,
        format: (value: string) => string,
    ): void {
        if (filter.operator !== 'between') {
            summary.text = format(filter.value);
            return;
        }
        const from = filter.value.trim() ? format(filter.value) : '';
        const to = filter.valueTo.trim() ? format(filter.valueTo) : '';
        if (from && to) {
            summary.text = `${from} – ${to}`;
        } else {
            summary.operator = from ? fromLabel : toLabel;
            summary.text = from || to;
        }
    }
}
