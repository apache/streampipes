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

import { Component, signal, viewChild } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import {
    MatCellDef,
    MatColumnDef,
    MatHeaderCellDef,
    MatTableDataSource,
} from '@angular/material/table';
import { MatSort, MatSortHeader } from '@angular/material/sort';
import { provideTranslateService } from '@ngx-translate/core';
import { BehaviorSubject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { SpTableComponent } from '../sp-table.component';
import { SpTableColumnFilterComponent } from './sp-table-column-filter.component';
import { SpTableCardDirective } from '../sp-actions/sp-table-card.directive';
import { SpAssetBrowserService } from '../../asset-browser/asset-browser.service';
import { AssetBrowserData } from '../../asset-browser/asset-browser.model';
import { FeatureCardService } from '../../feature-card-host/feature-card.service';
import {
    SpTableAssetContextConfig,
    SpTableColumnFilterConfig,
} from '../sp-table.model';

interface FilterRow {
    _id: string;
    name: string;
    running: boolean;
    messages: number;
    createdAt: number;
}

const NOW = Date.now();
const HOUR = 60 * 60 * 1000;

@Component({
    selector: 'sp-table-filter-host',
    imports: [
        SpTableComponent,
        SpTableColumnFilterComponent,
        SpTableCardDirective,
        MatColumnDef,
        MatHeaderCellDef,
        MatCellDef,
        MatSort,
        MatSortHeader,
    ],
    template: `
        <sp-table
            [dataSource]="dataSource"
            [columns]="columns"
            [nameSearchConfig]="{ enabled: true }"
            [columnFilters]="columnFilters"
            [favoriteIds]="favoriteIds"
            [assetContextConfig]="assetContextConfig"
            [toolbarPlacement]="toolbarPlacement()"
            matSort
            tableId="test"
            resourceIdKey="_id"
        >
            <ng-container matColumnDef="status">
                <th mat-header-cell *matHeaderCellDef>
                    Status
                    <sp-table-column-filter
                        columnId="status"
                    ></sp-table-column-filter>
                </th>
                <td mat-cell *matCellDef="let row">
                    {{ row.running ? 'Running' : 'Stopped' }}
                </td>
            </ng-container>
            <ng-container matColumnDef="name">
                <th mat-header-cell mat-sort-header *matHeaderCellDef>
                    Name
                    <sp-table-column-filter
                        columnId="name"
                    ></sp-table-column-filter>
                </th>
                <td mat-cell *matCellDef="let row">{{ row.name }}</td>
            </ng-container>
            <ng-container matColumnDef="messages">
                <th mat-header-cell *matHeaderCellDef>
                    Messages
                    <sp-table-column-filter
                        columnId="messages"
                    ></sp-table-column-filter>
                </th>
                <td mat-cell *matCellDef="let row">{{ row.messages }}</td>
            </ng-container>
            <ng-container matColumnDef="created">
                <th mat-header-cell *matHeaderCellDef>
                    Created
                    <sp-table-column-filter
                        columnId="created"
                    ></sp-table-column-filter>
                </th>
                <td mat-cell *matCellDef="let row">{{ row.createdAt }}</td>
            </ng-container>
            <ng-template spTableCard let-row>
                <article class="test-card">{{ row.name }}</article>
            </ng-template>
        </sp-table>
    `,
})
class SpTableFilterHostComponent {
    readonly toolbarPlacement = signal<'integrated' | 'page' | undefined>(
        undefined,
    );
    readonly table = viewChild.required(SpTableComponent<FilterRow>);

    dataSource = new MatTableDataSource<FilterRow>([
        {
            _id: 'r1',
            name: 'Press 01',
            running: true,
            messages: 226,
            createdAt: NOW - HOUR,
        },
        {
            _id: 'r2',
            name: 'Press 02',
            running: false,
            messages: 0,
            createdAt: NOW - 48 * HOUR,
        },
        {
            _id: 'r3',
            name: 'Conveyor 03',
            running: true,
            messages: 34,
            createdAt: NOW - 30 * 24 * HOUR - HOUR,
        },
    ]);
    columns = ['status', 'name', 'messages', 'created', 'assetContext'];
    favoriteIds = new Set(['r1', 'r2']);
    columnFilters: SpTableColumnFilterConfig<FilterRow>[] = [
        {
            columnId: 'status',
            label: 'Status',
            type: 'enum',
            options: [
                { value: 'Running', label: 'Running' },
                { value: 'Stopped', label: 'Stopped' },
            ],
            value: row => (row.running ? 'Running' : 'Stopped'),
        },
        { columnId: 'name', label: 'Name', type: 'text' },
        {
            columnId: 'messages',
            label: 'Messages',
            type: 'number',
            value: row => row.messages,
        },
        {
            columnId: 'created',
            label: 'Created',
            type: 'date',
            value: row => row.createdAt,
        },
    ];
    assetContextConfig: SpTableAssetContextConfig = {
        resourceLinkType: 'adapter',
        resourceIdKey: '_id',
        hideBelowWidth: 0,
    };
}

const assetData = {
    assets: [
        {
            assetId: 'asset-1',
            assetName: 'Press Line',
            assetLinks: ['r1', 'r2'].map(resourceId => ({
                resourceId,
                linkType: 'adapter',
                linkLabel: resourceId,
                editingDisabled: false,
                navigationActive: true,
                queryHint: '',
            })),
            assets: [],
            labelIds: [],
        },
    ],
    assetLinks: [],
    sites: [],
    labels: [],
} as unknown as AssetBrowserData;

const STORAGE_KEY = 'sp-table-column-filters-test';

describe('SpTableComponent column filters', () => {
    let fixture: ComponentFixture<SpTableFilterHostComponent>;

    async function setup(storedFilters?: object) {
        localStorage.clear();
        if (storedFilters) {
            localStorage.setItem(STORAGE_KEY, JSON.stringify(storedFilters));
        }
        await TestBed.configureTestingModule({
            imports: [SpTableFilterHostComponent],
            providers: [
                provideNoopAnimations(),
                provideTranslateService(),
                {
                    provide: SpAssetBrowserService,
                    useValue: {
                        assetData$: new BehaviorSubject<AssetBrowserData>(
                            assetData,
                        ),
                    },
                },
                {
                    provide: FeatureCardService,
                    useValue: { openFeatureCard: () => {} },
                },
            ],
        }).compileComponents();
        fixture = TestBed.createComponent(SpTableFilterHostComponent);
        fixture.detectChanges();
    }

    beforeEach(() => {
        window.matchMedia ??= query => ({
            matches: false,
            media: query,
            onchange: null,
            addListener: () => {},
            removeListener: () => {},
            addEventListener: () => {},
            removeEventListener: () => {},
            dispatchEvent: () => false,
        });
    });

    afterEach(() => {
        fixture?.destroy();
        TestBed.resetTestingModule();
        localStorage.clear();
    });

    const byCy = <E extends HTMLElement = HTMLElement>(cy: string) =>
        document.querySelector<E>(`[data-cy="${cy}"]`);

    function rowNames(): string[] {
        return Array.from(
            fixture.nativeElement.querySelectorAll(
                'tr[mat-row] td:nth-child(2)',
            ),
        ).map(cell => (cell as HTMLElement).textContent.trim());
    }

    function render() {
        fixture.detectChanges();
        return fixture.whenStable();
    }

    async function openFilter(columnId: string) {
        byCy(`sp-table-column-filter-${columnId}`).click();
        await render();
    }

    async function openValueList() {
        byCy('sp-table-column-filter-value-search').dispatchEvent(
            new Event('focusin'),
        );
        await render();
    }

    async function tickOption(value: string) {
        await openValueList();
        byCy(`sp-table-column-filter-option-${value}`).click();
        await render();
    }

    async function chooseOperator(operator: string) {
        byCy('sp-table-column-filter-operator')
            .querySelector<HTMLElement>('.mat-mdc-select-trigger')
            .click();
        await render();
        byCy(`sp-table-column-filter-operator-${operator}`).click();
        await render();
    }

    async function closePanel() {
        byCy('sp-table-column-filter-done').click();
        await render();
    }

    it('filters the rows with a value from the column panel', async () => {
        await setup();

        await openFilter('status');
        expect(byCy('sp-table-column-filter-panel')).not.toBeNull();
        await tickOption('Stopped');
        await closePanel();

        expect(byCy('sp-table-column-filter-panel')).toBeNull();
        expect(rowNames()).toEqual(['Press 02']);
        expect(byCy('sp-table-filter-chip-status').textContent).toContain(
            'Stopped',
        );
        expect(fixture.componentInstance.table().filteredRowCount).toBe(1);
        expect(
            byCy('sp-table-column-filter-status').classList.contains(
                'column-filter-button--active',
            ),
        ).toBe(true);
    });

    it('filters by the asset context of the rows', async () => {
        await setup();

        await openFilter('assetContext');
        await tickOption('Press Line');
        await closePanel();

        expect(rowNames()).toEqual(['Press 01', 'Press 02']);
        expect(byCy('sp-table-filter-chip-assetContext').textContent).toContain(
            'Press Line',
        );
    });

    it('does not sort or select the column when the filter button is clicked', async () => {
        await setup();
        const table = fixture.componentInstance.table();
        const header = byCy('sp-table-column-filter-name').closest('th');
        header.click();
        await render();
        expect(header.getAttribute('aria-sort')).toBe('ascending');

        await openFilter('name');

        expect(header.getAttribute('aria-sort')).toBe('ascending');
        expect(table.columnFilterService.openFilter()?.columnId).toBe('name');
        expect(table.selectedRows).toEqual([]);
    });

    it('counts the rows per value that the other filters leave', async () => {
        await setup({
            name: {
                operator: 'contains',
                value: 'press',
                valueTo: '',
                values: [],
            },
        });

        await openFilter('status');
        await openValueList();
        const count = (value: string) =>
            byCy(`sp-table-column-filter-option-${value}`)
                .querySelector('.column-filter-panel__count')
                .textContent.trim();

        expect(count('Running')).toBe('1');
        expect(count('Stopped')).toBe('1');
    });

    it('applies typed text after the search delay', async () => {
        await setup();

        await openFilter('name');
        const input = byCy<HTMLInputElement>('sp-table-column-filter-text');
        input.value = 'conv';
        input.dispatchEvent(new Event('input'));
        await new Promise(resolve => setTimeout(resolve, 200));
        await render();

        expect(rowNames()).toEqual(['Conveyor 03']);
    });

    it('combines the search and the column filters', async () => {
        await setup({
            status: {
                operator: 'is',
                value: '',
                valueTo: '',
                values: ['Running'],
            },
        });
        const table = fixture.componentInstance.table();

        table.onNameSearchInput('press');
        await new Promise(resolve => setTimeout(resolve, 200));
        await render();
        expect(rowNames()).toEqual(['Press 01']);

        table.onNameSearchInput('zzz');
        await new Promise(resolve => setTimeout(resolve, 200));
        await render();
        expect(byCy('sp-table-empty-message').textContent.trim()).toBe(
            'No entries match the current filters and search.',
        );

        byCy('sp-table-empty-clear-filters').click();
        await render();
        expect(byCy('sp-table-empty-message').textContent.trim()).toBe(
            'No entries match the current search.',
        );
    });

    it('restores stored filters and stores changes per table', async () => {
        await setup({
            messages: {
                operator: 'atLeast',
                value: '100',
                valueTo: '',
                values: [],
            },
            unknownColumn: { operator: 'is', values: ['x'] },
        });

        expect(rowNames()).toEqual(['Press 01']);

        byCy('sp-table-filter-chip-remove-messages').click();
        await render();

        expect(rowNames()).toEqual(['Press 01', 'Press 02', 'Conveyor 03']);
        expect(JSON.parse(localStorage.getItem(STORAGE_KEY))).toEqual({});
    });

    it('combines the favorites filter with the column filters', async () => {
        await setup({
            status: {
                operator: 'is',
                value: '',
                valueTo: '',
                values: ['Running'],
            },
        });
        expect(rowNames()).toEqual(['Press 01', 'Conveyor 03']);

        fixture.componentInstance.table().toggleFavoritesOnly();
        await render();

        expect(rowNames()).toEqual(['Press 01']);
    });

    it('offers "Is empty" only for text columns that allow it', async () => {
        await setup();
        const operators = async () => {
            byCy('sp-table-column-filter-operator')
                .querySelector<HTMLElement>('.mat-mdc-select-trigger')
                .click();
            await render();
            return Array.from(
                document.querySelectorAll(
                    '[data-cy^="sp-table-column-filter-operator-"]',
                ),
            ).map(option => option.getAttribute('data-cy'));
        };

        await openFilter('name');
        expect(await operators()).not.toContain(
            'sp-table-column-filter-operator-empty',
        );
        document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
        await closePanel();

        const host = fixture.componentInstance;
        host.columnFilters = host.columnFilters.map(config =>
            config.columnId === 'name'
                ? { ...config, allowEmpty: true }
                : config,
        );
        fixture.detectChanges();
        await render();

        await openFilter('name');
        expect(await operators()).toContain(
            'sp-table-column-filter-operator-empty',
        );
    });

    it('offers no condition for value lists', async () => {
        await setup();

        await openFilter('status');

        expect(byCy('sp-table-column-filter-operator')).toBeNull();
        expect(byCy('sp-table-column-filter-result').textContent).toContain(
            '3',
        );
    });

    it('applies a date preset only once it is chosen', async () => {
        await setup();

        await openFilter('created');
        await closePanel();
        expect(rowNames()).toHaveLength(3);

        await openFilter('created');
        await chooseOperator('last24h');
        await closePanel();

        expect(rowNames()).toEqual(['Press 01']);
        expect(byCy('sp-table-filter-chip-created').textContent).toContain(
            'In the last 24 hours',
        );
    });

    it('normalizes typed numbers in the filter and its chip', async () => {
        await setup();

        await openFilter('messages');
        const input = byCy<HTMLInputElement>('sp-table-column-filter-number');
        input.value = '034';
        input.dispatchEvent(new Event('input'));
        await closePanel();

        expect(rowNames()).toEqual(['Press 01', 'Conveyor 03']);
        expect(
            byCy('sp-table-filter-chip-messages').textContent.replace(
                /\s+/g,
                ' ',
            ),
        ).toContain('Messages: At least 34');
    });

    it('shows the filter bar in the list view only while a filter is active', async () => {
        await setup();
        expect(byCy('sp-table-filter-bar')).toBeNull();

        await openFilter('status');
        await tickOption('Running');
        await closePanel();
        expect(byCy('sp-table-filter-bar')).not.toBeNull();
        expect(byCy('sp-table-add-filter')).toBeNull();

        byCy('sp-table-clear-filters').click();
        await render();
        expect(byCy('sp-table-filter-bar')).toBeNull();
    });

    it('keeps the page filter picker inline and preserves active chips across views', async () => {
        await setup();
        const host = fixture.componentInstance;
        host.table().setViewMode('cards');
        await render();
        expect(byCy('sp-table-filter-bar')).toBeNull();
        expect(
            byCy('sp-table-add-filter').closest('.grouping-toolbar'),
        ).not.toBeNull();

        byCy('sp-table-add-filter').click();
        await render();
        byCy('sp-table-column-filter-pick-status').click();
        await render();
        await tickOption('Running');
        await closePanel();
        expect(byCy('sp-table-filter-chip-status')).not.toBeNull();

        host.table().setViewMode('list');
        await render();
        expect(byCy('sp-table-add-filter')).toBeNull();
        expect(byCy('sp-table-filter-chip-status')).not.toBeNull();
    });

    it('keeps the column picker in the filter bar for an integrated toolbar', async () => {
        await setup();
        fixture.componentInstance.toolbarPlacement.set('integrated');
        fixture.componentInstance.table().setViewMode('cards');
        await render();
        expect(byCy('sp-table-filter-count')).toBeNull();
        expect(
            byCy('sp-table-filter-bar').contains(byCy('sp-table-add-filter')),
        ).toBe(true);

        byCy('sp-table-add-filter').click();
        await render();
        byCy('sp-table-column-filter-pick-status').click();
        await render();
        await tickOption('Running');

        expect(fixture.componentInstance.dataSource.filteredData).toHaveLength(
            2,
        );
    });
});
