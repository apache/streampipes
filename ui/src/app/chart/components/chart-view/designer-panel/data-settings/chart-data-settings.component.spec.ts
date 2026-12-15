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

import { OverlayContainer } from '@angular/cdk/overlay';
import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import { DatalakeRestService } from '@streampipes/platform-services';
import { SpAssetBrowserService } from '@streampipes/shared-ui';
import { of, Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ChartConfigurationService } from '../../../../../chart-shared/services/chart-configuration.service';
import { ChartDataSettingsComponent } from './chart-data-settings.component';
import { FilterSelectionPanelComponent } from './filter-selection-panel/filter-selection-panel.component';

function dataset(measureName: string, names: string[]) {
    return {
        measureName,
        elementId: 'id-' + measureName,
        eventSchema: {
            eventProperties: names.map(runtimeName => ({
                runtimeName,
                propertyScope: 'DIMENSION_PROPERTY',
                runtimeType: 'http://www.w3.org/2001/XMLSchema#string',
                semanticType: 'original',
            })),
        },
    };
}

function setup({
    automatic = false,
    missingFields = false,
    filters = false,
    shared = false,
    newChart = false,
    pendingList = false,
    queryParams = {},
    withoutMeasure = false,
    legacy = false,
} = {}) {
    const first = dataset('A', ['assetId', 'causeCategoryLevel1']);
    const second = dataset('B', shared ? ['assetId', 'machine'] : ['machine']);
    const summary = new Subject<{ resources: ReturnType<typeof dataset>[] }>();
    const getMeasurementSummary = vi.fn(() =>
        of({ resources: [first, second] }),
    );
    if (pendingList) getMeasurementSummary.mockReturnValueOnce(summary);
    const load = vi.fn((id: string) =>
        of(id === first.elementId ? first : second),
    );
    const restore = vi.fn((_identifier: string) => of(first));
    const tags = vi.fn((name: string, _fields: string[]) =>
        of({ assetId: [name] }),
    );
    TestBed.configureTestingModule({
        providers: [
            provideTranslateService(),
            provideRouter([]),
            {
                provide: ActivatedRoute,
                useValue: { snapshot: { queryParams } },
            },
            provideHttpClient(),
            {
                provide: SpAssetBrowserService,
                useValue: { assetData$: of({ assets: [] }) },
            },
            {
                provide: DatalakeRestService,
                useValue: {
                    getTagValues: tags,
                    getMeasurementSummary,
                    getMeasurement: load,
                    getMeasurementByName: restore,
                },
            },
        ],
    });
    const expression = {
        type: 'group',
        operator: 'AND',
        children: [
            {
                type: 'condition',
                field: 'assetId',
                operator: '=',
                condition: 'A',
            },
            {
                type: 'group',
                operator: 'OR',
                children: [
                    {
                        type: 'condition',
                        field: 'causeCategoryLevel1',
                        operator: '=',
                        condition: 'fault',
                    },
                ],
            },
        ],
    };
    const source = {
        measureName: first.measureName,
        datasetId: legacy ? undefined : first.elementId,
        measure: withoutMeasure ? undefined : first,
        queryType: 'raw',
        queryConfig: {
            limit: 100,
            page: 1,
            resultLabelOverrides: {} as Record<string, string>,
            fields: missingFields
                ? undefined
                : automatic
                  ? []
                  : first.eventSchema.eventProperties.map(
                        ({ runtimeName }) => ({
                            runtimeName,
                            selected: true,
                            numeric: false,
                        }),
                    ),
            groupBy: [],
            selectedFilters: filters
                ? [
                      {
                          field: { runtimeName: 'assetId' },
                          operator: '=',
                          value: 'A',
                      },
                  ]
                : [],
            filterExpression: filters ? expression : undefined,
        },
    };
    const widget = {
        widgetType: 'table',
        visualizationConfig: { selectedColumns: [{ runtimeName: 'assetId' }] },
        dataConfig: { sourceConfigs: newChart ? [] : [source] },
    };
    const fixture = TestBed.createComponent(ChartDataSettingsComponent);
    fixture.componentRef.setInput('dataConfig', widget.dataConfig);
    fixture.componentRef.setInput('currentlyConfiguredWidget', widget);
    fixture.detectChanges();
    const panel: HTMLElement = fixture.nativeElement;
    const overlay = TestBed.inject(OverlayContainer).getContainerElement();
    const picker = panel.querySelector<HTMLButtonElement>(
        '[data-cy=data-explorer-select-data-set]',
    );
    const open = () => {
        panel
            .querySelector<HTMLButtonElement>(
                '[data-cy=data-explorer-select-data-set]',
            )
            .click();
        fixture.detectChanges();
    };
    const select = (value: typeof first) => {
        open();
        overlay
            .querySelector<HTMLButtonElement>(
                '[data-cy=chart-dataset-' + value.measureName + ']',
            )
            .click();
        fixture.detectChanges();
    };
    const click = (label: string) => {
        Array.from(panel.querySelectorAll('button'))
            .find(b => b.textContent.trim() === label)
            .click();
        fixture.detectChanges();
    };
    const notice = () => panel.querySelector('[data-cy=chart-dataset-changes]');
    return {
        fixture,
        summary,
        panel,
        picker,
        overlay,
        open,
        select,
        click,
        notice,
        first,
        second,
        source,
        widget,
        load,
        restore,
        tags,
        expression,
    };
}

describe('Chart dataset list', () => {
    it.each([{ datasetId: 'id-B', measureName: 'A' }, { measureName: 'B' }])(
        'loads a linked dataset by ID for %o',
        queryParams => {
            const { fixture, load, second } = setup({
                newChart: true,
                queryParams,
            });
            expect(load).toHaveBeenCalledWith(second.elementId);
            expect(fixture.componentInstance.sourceConfig).toMatchObject({
                datasetId: second.elementId,
                measureName: second.measureName,
                queryConfig: {
                    groupBy: [{ runtimeName: 'machine', selected: false }],
                    limit: 100,
                },
            });
        },
    );

    it.each([false, true])(
        'restores a saved query with legacy name only = %s',
        legacy => {
            const { restore, source, first, expression } = setup({
                legacy,
                withoutMeasure: true,
                filters: true,
            });
            expect(restore).toHaveBeenCalledWith(
                legacy ? first.measureName : first.elementId,
            );
            expect(source.datasetId).toBe(first.elementId);
            expect(source.queryConfig.filterExpression).toEqual(expression);
        },
    );

    it('matches a renamed dataset by its ID even if the old name is reused', () => {
        const { fixture, summary, first, second, panel } = setup({
            pendingList: true,
        });
        summary.next({
            resources: [
                { ...first, measureName: 'Renamed' },
                { ...second, measureName: first.measureName },
            ],
        });
        fixture.detectChanges();
        expect(
            panel.querySelector<HTMLButtonElement>(
                '[data-cy=data-explorer-select-data-set]',
            ).value,
        ).toBe('Renamed');
    });

    it('shows a spinner until the list arrives for an existing chart', () => {
        const { panel, fixture, first, summary } = setup({ pendingList: true });
        expect(panel.querySelector('[role=status] mat-spinner')).toBeTruthy();
        expect(panel.textContent).not.toContain('No datasets available');
        summary.next({ resources: [first] });
        fixture.detectChanges();
        expect(panel.querySelector('mat-spinner')).toBeNull();
        expect(panel.querySelector('sp-dataset-picker')).toBeTruthy();
        expect(panel.textContent).not.toContain('No datasets available');
    });

    it('only shows the empty state after a successful empty response for a new chart', () => {
        const { panel, fixture, summary } = setup({
            pendingList: true,
            newChart: true,
        });
        expect(panel.querySelector('[role=status] mat-spinner')).toBeTruthy();
        expect(panel.textContent).not.toContain('No datasets available');
        summary.next({ resources: [] });
        fixture.detectChanges();
        expect(panel.querySelector('mat-spinner')).toBeNull();
        expect(panel.textContent).toContain('No datasets available');
    });

    it('offers retry instead of an empty state when the list fails', () => {
        const { panel, fixture, summary, click } = setup({ pendingList: true });
        summary.error(new Error('unavailable'));
        fixture.detectChanges();
        expect(panel.querySelector('mat-spinner')).toBeNull();
        expect(panel.textContent).toContain('Could not load datasets');
        expect(panel.textContent).not.toContain('No datasets available');
        click('Retry');
        expect(panel.querySelector('sp-dataset-picker')).toBeTruthy();
        expect(panel.textContent).not.toContain('Could not load datasets');
    });
});

describe('Chart dataset changes', () => {
    it('initializes missing fields in older saved charts', () => {
        const { source } = setup({ missingFields: true });
        expect(source.queryConfig.fields.map(field => field.selected)).toEqual([
            true,
            true,
        ]);
    });

    it('reconciles a saved query even when the previous schema is still loading', () => {
        const {
            first,
            second,
            summary,
            restore,
            source,
            select,
            fixture,
            notice,
        } = setup({ filters: true, withoutMeasure: true, pendingList: true });
        const pending = new Subject<typeof first>();
        restore.mockReturnValueOnce(pending);
        summary.next({ resources: [first, second] });
        fixture.detectChanges();
        expect(pending.observed).toBe(true);
        select(second);
        expect(pending.observed).toBe(false);
        pending.next(first);
        expect(source.datasetId).toBe(second.elementId);
        expect(source.queryConfig.fields).toMatchObject([
            { runtimeName: 'machine', selected: false },
        ]);
        expect(source.queryConfig.selectedFilters).toEqual([]);
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notice().textContent).toContain('Advanced filter removed');
        expect(notice().textContent).not.toContain('Undo dataset switch');
    });

    it('retains compatible labels across modes and restores the original labels on undo', () => {
        const { source, select, second, panel, click } = setup({
            shared: true,
            filters: true,
        });
        const original = {
            'assetId:0': 'Asset',
            'mode_assetId:0': 'Most common asset',
            'causeCategoryLevel1:0': 'Cause',
        };
        source.queryConfig.resultLabelOverrides = original;
        select(second);
        expect(source.queryConfig.resultLabelOverrides).toEqual({
            'assetId:0': 'Asset',
            'mode_assetId:0': 'Most common asset',
        });
        expect(
            panel
                .querySelector('[data-cy=chart-section-labels] summary small')
                .textContent.trim(),
        ).toBe('Asset');
        click('Undo dataset switch');
        expect(source.queryConfig.resultLabelOverrides).toEqual(original);
        expect(
            source.queryConfig.resultLabelOverrides['causeCategoryLevel1:0'],
        ).toBe('Cause');
    });

    it('replaces untouched defaults without reporting lost selections', () => {
        const { select, second, notice, source } = setup({ automatic: true });
        select(second);
        expect(notice()).toBeNull();
        expect(source.queryConfig.fields).toMatchObject([
            { runtimeName: 'machine', selected: true },
        ]);
    });

    it('reports explicit field edits even if the initial selection was automatic', async () => {
        const { select, second, notice, panel, fixture } = setup({
            automatic: true,
        });
        await fixture.whenStable();
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=chart-field-assetId] input',
            )
            .click();
        fixture.detectChanges();
        select(second);
        expect(notice().textContent).toContain('causeCategoryLevel1');
        expect(notice().textContent).not.toContain('assetId');
    });

    it('hides grouping and its banner action when no dimensions remain', () => {
        const { select, first, second, panel, fixture, notice, click, source } =
            setup({
                automatic: true,
            });
        second.eventSchema.eventProperties[0].propertyScope =
            'MEASUREMENT_PROPERTY';
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=data-explorer-group-by-assetId] input',
            )
            .click();
        fixture.detectChanges();
        select(second);

        expect(panel.querySelector('sp-group-selection-panel')).toBeNull();
        expect(source.queryConfig.groupBy).toEqual([]);
        expect(notice().textContent).toContain('Grouping removed');
        expect(notice().textContent).toContain('assetId');
        expect(notice().textContent).not.toContain('Group by');
        click('Dismiss');
        expect(notice()).toBeNull();

        select(first);
        const group = panel.querySelector('[data-cy=chart-section-group]');
        expect(group.querySelectorAll('mat-checkbox')).toHaveLength(2);
        expect(group.querySelector('sp-field-selection-actions')).toBeTruthy();
        expect(group.querySelector('input:checked')).toBeNull();
    });

    it('shows grouping only for dimensions, even when they are not selected as fields', () => {
        const { select, second, panel } = setup({ shared: true });
        second.eventSchema.eventProperties[0].propertyScope =
            'MEASUREMENT_PROPERTY';
        select(second);
        const group = panel.querySelector('[data-cy=chart-section-group]');
        expect(group.querySelector('sp-field-selection-actions')).toBeNull();
        expect(group.querySelectorAll('mat-checkbox')).toHaveLength(1);
        expect(
            group.querySelector('[data-cy=data-explorer-group-by-machine]'),
        ).toBeTruthy();
        expect(
            panel.querySelector<HTMLInputElement>(
                '[data-cy=chart-field-machine] input',
            ).checked,
        ).toBe(false);
    });

    it('keeps lost grouping visible separately from automatic fields', () => {
        const { select, second, notice, panel, fixture, click } = setup({
            automatic: true,
        });
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=data-explorer-group-by-assetId] input',
            )
            .click();
        fixture.detectChanges();
        select(second);
        expect(notice().textContent).toContain('Grouping removed');
        expect(notice().textContent).not.toContain('Unavailable fields');
        click('Group by');
        expect(
            panel.querySelector<HTMLDetailsElement>(
                'sp-group-selection-panel details',
            ).open,
        ).toBe(true);
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=data-explorer-group-by-machine] input',
            )
            .click();
        fixture.detectChanges();
        expect(notice()).toBeNull();
    });

    it('opens Fields when no selections survive and clears the notice after a replacement', () => {
        const { select, second, notice, panel, click, fixture } = setup();
        select(second);
        expect(notice().textContent).toContain('assetId, causeCategoryLevel1');
        expect(notice().textContent).not.toContain('filter');
        const section = panel.querySelector<HTMLDetailsElement>(
            'sp-field-selection-panel details',
        );
        expect(section.open).toBe(true);
        section.open = false;
        click('Choose fields');
        expect(section.open).toBe(true);
        expect(document.activeElement).toBe(section.querySelector('summary'));
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=chart-field-machine] input',
            )
            .click();
        fixture.detectChanges();
        expect(notice()).toBeNull();
    });

    it('keeps fields with changed semantics and supports dismissal without changing the query', () => {
        const { select, second, notice, source, click } = setup({
            shared: true,
        });
        second.eventSchema.eventProperties[0].semanticType = 'changed';
        select(second);
        expect(notice().textContent).toContain('Semantic type changed');
        expect(
            source.queryConfig.fields.find(f => f.runtimeName === 'assetId')
                .selected,
        ).toBe(true);
        const before = structuredClone(source.queryConfig);
        click('Dismiss');
        select({ ...second });
        expect(notice()).toBeNull();
        expect(source.queryConfig).toEqual(before);
    });

    it('only clears the search text when using the search reset button', () => {
        const { source, picker, open, overlay, fixture, load } = setup({
            filters: true,
        });
        const before = structuredClone(source.queryConfig);
        open();
        const search = overlay.querySelector<HTMLInputElement>(
            '[data-cy=chart-dataset-search]',
        );
        search.value = 'b';
        search.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        expect(overlay.querySelectorAll('[aria-pressed]')).toHaveLength(1);
        overlay
            .querySelector<HTMLButtonElement>('[data-cy=chart-clear-search]')
            .click();
        fixture.detectChanges();
        expect(search.value).toBe('');
        expect(overlay.querySelectorAll('[aria-pressed]')).toHaveLength(2);
        expect(picker.value).toBe('A');
        expect(source.queryConfig).toEqual(before);
        expect(load).not.toHaveBeenCalled();
    });

    it('clears both filter modes only after confirming a dataset reset', () => {
        const { select, second, source, notice, open, overlay, fixture } =
            setup({ filters: true });
        open();
        const clear = () => {
            Array.from(overlay.querySelectorAll('button'))
                .find(b => b.textContent.includes('Clear dataset selection'))
                .click();
            fixture.detectChanges();
        };
        clear();
        expect(source.measureName).toBe('A');
        expect(source.datasetId).toBe('id-A');
        clear();
        expect(source.measureName).toBe('');
        expect(source.datasetId).toBeUndefined();

        select(second);
        expect(source.queryConfig.selectedFilters).toEqual([]);
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notice()).toBeNull();
    });

    it('explains fallback and can restore the whole query and mappings', async () => {
        const {
            select,
            second,
            source,
            widget,
            notice,
            click,
            panel,
            expression,
        } = setup({ filters: true, shared: true });
        const configuration = TestBed.inject(ChartConfigurationService);
        const refresh = vi.spyOn(configuration, 'notify');
        select(second);
        expect(source.datasetId).toBe(second.elementId);
        await expect
            .poll(() => refresh.mock.lastCall?.[0].datasetChange)
            .toBe('switch');
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notice().textContent).toContain('Simple filters now apply');
        click('Review filters');
        expect(
            panel.querySelector<HTMLDetailsElement>(
                'sp-filter-selection-panel details',
            ).open,
        ).toBe(true);
        widget.visualizationConfig.selectedColumns = [];
        click('Undo dataset switch');
        await expect
            .poll(() => refresh.mock.lastCall?.[0].datasetChange)
            .toBe('restore');
        expect(source.measureName).toBe('A');
        expect(source.datasetId).toBe('id-A');
        expect(source.queryConfig.filterExpression).toEqual(expression);
        expect(widget.visualizationConfig.selectedColumns).toEqual([
            { runtimeName: 'assetId' },
        ]);
        expect(notice()).toBeNull();
    });

    it('keeps the filter warning until review but retires undo after an edit', () => {
        const { select, second, notice, panel, fixture, click } = setup({
            filters: true,
        });
        select(second);
        expect(notice().textContent).toContain('No filters are active');
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=chart-field-machine] input',
            )
            .click();
        fixture.detectChanges();
        expect(notice().textContent).not.toContain('Undo dataset switch');
        expect(notice().textContent).not.toContain('Unavailable fields');
        expect(notice().textContent).toContain('Advanced filter removed');
        click('Review filters');
        click('Add Filter');
        expect(notice()).toBeNull();
    });

    it('avoids a query for a blank filter and refreshes only once when removing a filter', () => {
        const { fixture, source, panel, click } = setup();
        const notify = vi.spyOn(
            TestBed.inject(ChartConfigurationService),
            'notify',
        );
        click('Add Filter');
        expect(notify).not.toHaveBeenCalled();
        Object.assign(source.queryConfig.selectedFilters[0], {
            field: { runtimeName: 'assetId' },
            value: 'A',
        });
        fixture.detectChanges();
        panel
            .querySelector<HTMLButtonElement>(
                '[data-cy=design-panel-data-settings-remove-filter]',
            )
            .click();
        expect(source.queryConfig.selectedFilters).toEqual([]);
        expect(notify).toHaveBeenCalledTimes(1);
    });

    it('refreshes complete filters alongside drafts and drops a cleared string value', async () => {
        const { fixture, source, panel, click, overlay } = setup();
        const notify = vi.spyOn(
            TestBed.inject(ChartConfigurationService),
            'notify',
        );
        click('Add Filter');
        panel
            .querySelector<HTMLElement>(
                '[data-cy=design-panel-data-settings-filter-field]',
            )
            .click();
        fixture.detectChanges();
        overlay.querySelector<HTMLElement>('mat-option').click();
        fixture.detectChanges();
        await fixture.whenStable();
        expect(notify).not.toHaveBeenCalled();
        const input = panel.querySelector<HTMLInputElement>(
            '[data-cy=design-panel-data-settings-filter-value]',
        );
        const editValue = (value: string) => {
            input.value = value;
            input.dispatchEvent(new Event('input'));
            input.dispatchEvent(new Event('change'));
            fixture.detectChanges();
        };
        editValue('A');
        expect(notify).toHaveBeenCalledTimes(1);
        click('Add Filter');
        expect(notify).toHaveBeenCalledTimes(1);
        editValue('007');
        expect(source.queryConfig.selectedFilters[0].value).toBe('"007"');
        expect(notify).toHaveBeenCalledTimes(2);
        editValue('');
        expect(source.queryConfig.selectedFilters[0].value).toBe('');
        expect(notify).toHaveBeenCalledTimes(3);
        expect(
            panel.querySelector('[data-cy=chart-section-filters] summary')
                .textContent,
        ).toContain('No filters');
    });

    it('refreshes when switching from an advanced filter to simple filters with a draft row', () => {
        const { fixture, click, source } = setup({ filters: true });
        const notify = vi.spyOn(
            TestBed.inject(ChartConfigurationService),
            'notify',
        );
        const panel: FilterSelectionPanelComponent = fixture.debugElement.query(
            By.directive(FilterSelectionPanelComponent),
        ).componentInstance;
        panel.onFilterChange(panel.sourceConfig.queryConfig.selectedFilters[0]);
        click('Add Filter');
        expect(notify).not.toHaveBeenCalled();
        click('Clear & use simple filters');
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notify).toHaveBeenCalledTimes(1);
    });

    it.each(['aggregated', 'single'])(
        'keeps dimension filters editable in %s mode',
        async mode => {
            const { fixture, source, panel, click } = setup({ filters: true });
            click('Clear & use simple filters');
            source.queryType = mode;
            fixture.componentInstance.changeDataAggregation();
            fixture.detectChanges();
            await fixture.whenStable();
            fixture.detectChanges();
            expect(source.queryConfig.fields).toEqual([]);
            expect(
                panel.querySelector(
                    '[data-cy=design-panel-data-settings-filter-field]',
                ).textContent,
            ).toContain('assetId');
            const filterPanel: FilterSelectionPanelComponent =
                fixture.debugElement.query(
                    By.directive(FilterSelectionPanelComponent),
                ).componentInstance;
            expect(filterPanel.activeFilterCount).toBe(1);
        },
    );

    it('reloads tag suggestions and discards late results from the previous dataset', () => {
        const { select, second, first, tags, fixture } = setup({
            shared: true,
        });
        const late = new Subject<{ assetId: string[] }>();
        tags.mockReturnValueOnce(late);
        select(second);
        expect(tags).toHaveBeenLastCalledWith(second.elementId, [
            'assetId',
            'machine',
        ]);
        select(first);
        late.next({ assetId: ['old'] });
        const filterPanel: FilterSelectionPanelComponent =
            fixture.debugElement.query(
                By.directive(FilterSelectionPanelComponent),
            ).componentInstance;
        expect(filterPanel.tagValues.get('assetId')).toEqual([first.elementId]);
    });

    it('restores the current picker on load failure and allows retry', () => {
        const { select, second, panel, source, load, fixture, picker, click } =
            setup();
        const pending = new Subject<typeof second>();
        load.mockReturnValueOnce(pending);
        select(second);
        expect(panel.textContent).toContain('Loading dataset');
        expect(source.measureName).toBe('A');
        expect(source.datasetId).toBe('id-A');
        pending.error(new Error('unavailable'));
        fixture.detectChanges();
        expect(picker.value).toBe('A');
        expect(panel.textContent).toContain('Could not load dataset');
        click('Retry');
        expect(source.measureName).toBe('B');
        expect(source.datasetId).toBe(second.elementId);
        expect(load).toHaveBeenLastCalledWith(second.elementId);
        expect(panel.textContent).not.toContain('Could not load dataset');
    });
});

describe('Chart query controls', () => {
    it('starts on raw data with a visible limit, fields expanded and query collapsed', () => {
        const { fixture, panel, picker } = setup();
        const translate = TestBed.inject(TranslateService);
        const key = 'Up to {{limit}} raw results';
        translate.setTranslation('en', { [key]: key });
        translate.use('en');
        fixture.detectChanges();
        expect(fixture.componentInstance.makeSourceConfig()).toMatchObject({
            queryType: 'raw',
            queryConfig: { limit: 100, page: 1 },
        });
        expect(picker.value).toBe('A');
        expect(
            panel.querySelector('sp-field-selection-panel details[open]'),
        ).toBeTruthy();
        expect(
            panel.querySelector('[data-cy=data-explorer-field-search]'),
        ).toBeNull();
        const query = panel.querySelector<HTMLDetailsElement>(
            '[data-cy=chart-section-query] details',
        );
        expect(query.open).toBe(false);
        const status = panel.querySelector('[data-cy=chart-raw-limit]');
        expect(status.textContent).toBe('Up to 100 raw results');
        panel
            .querySelector<HTMLButtonElement>('[data-cy=chart-edit-limit]')
            .click();
        expect(query.open).toBe(true);
        const input = query.querySelector<HTMLInputElement>(
            'input[aria-label=Limit]',
        );
        expect(document.activeElement).toBe(input);
        input.value = '500';
        input.dispatchEvent(new Event('change'));
        fixture.detectChanges();
        expect(status.textContent).toBe('Up to 500 raw results');
        query
            .querySelector<HTMLButtonElement>(
                '[data-cy=data-explorer-query-type-aggregated] button',
            )
            .click();
        fixture.detectChanges();
        expect(panel.querySelector('[data-cy=chart-raw-limit]')).toBeNull();
        expect(query.querySelector('summary').textContent).not.toContain(
            'undefined',
        );
    });

    it('uses a bounded first page when switching a saved aggregation without paging to raw', () => {
        const { fixture, source, panel } = setup();
        source.queryType = 'aggregated';
        delete source.queryConfig.limit;
        delete source.queryConfig.page;
        fixture.detectChanges();
        panel
            .querySelector<HTMLButtonElement>(
                'mat-button-toggle[value=raw] button',
            )
            .click();
        fixture.detectChanges();
        expect(source.queryConfig).toMatchObject({ limit: 100, page: 1 });
    });

    it('keeps the previous paging settings if an edit would disable paging', () => {
        const { panel, source, fixture } = setup();
        const notify = vi.spyOn(
            TestBed.inject(ChartConfigurationService),
            'notify',
        );
        for (const input of panel.querySelectorAll<HTMLInputElement>(
            '[data-cy=chart-section-query] input[type=number]',
        )) {
            const previous = input.value;
            for (const invalid of ['', '0', '-1', '1.5']) {
                input.value = invalid;
                input.dispatchEvent(new Event('change'));
                fixture.detectChanges();
                expect(input.value).toBe(previous);
            }
        }
        expect(source.queryConfig).toMatchObject({ limit: 100, page: 1 });
        expect(notify).not.toHaveBeenCalled();
    });
});
