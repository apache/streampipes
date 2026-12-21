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

import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ChartConfigurationService } from '../../../../../chart-shared/services/chart-configuration.service';
import { setupDataSettings as setup } from './chart-data-settings.fixture';
import { FieldSelectionPanelComponent } from './field-selection-panel/field-selection-panel.component';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';
import english from '../../../../../../../deployment/i18n/en.json';

function useEnglishTranslations(): void {
    const translate = TestBed.inject(TranslateService);
    translate.setTranslation('en', english);
    translate.use('en');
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
        click('chart-retry-datasets');
        expect(panel.querySelector('sp-dataset-picker')).toBeTruthy();
        expect(panel.textContent).not.toContain('Could not load datasets');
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
        const { select, second, source, notice, open, overlay, click } = setup({
            filters: true,
        });
        open();
        click('chart-clear-dataset', overlay);
        expect(source.measureName).toBe('A');
        expect(source.datasetId).toBe('id-A');
        click('chart-confirm-clear-dataset', overlay);
        expect(source.measureName).toBe('');
        expect(source.datasetId).toBeUndefined();

        select(second);
        expect(source.queryConfig.selectedFilters).toEqual([]);
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notice()).toBeNull();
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
        click('chart-retry-dataset');
        expect(source.measureName).toBe('B');
        expect(source.datasetId).toBe(second.elementId);
        expect(load).toHaveBeenLastCalledWith(second.elementId);
        expect(panel.textContent).not.toContain('Could not load dataset');
    });
});

describe('Chart field selection', () => {
    it('lists all fields and applies bulk selection only to search matches', async () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService()],
        });
        useEnglishTranslations();
        const fixture = TestBed.createComponent(FieldSelectionPanelComponent);
        const eventProperties = Array.from({ length: 8 }, (_, i) => ({
            runtimeName: 'sensor-' + i,
        }));
        fixture.componentRef.setInput('queryType', 'raw');
        fixture.componentRef.setInput(
            'fields',
            eventProperties.map((field, index) => ({
                ...field,
                selected: index < 3,
            })),
        );
        fixture.detectChanges();
        const panel: HTMLElement = fixture.nativeElement;
        const rows = () => panel.querySelectorAll('sp-field-selection');
        expect(rows()).toHaveLength(8);

        const search = panel.querySelector<HTMLInputElement>(
            '[data-cy=data-explorer-field-search]',
        );
        search.value = 'sensor-7';
        search.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        expect(rows()).toHaveLength(1);
        expect(rows()[0].textContent).toContain('sensor-7');
        panel
            .querySelector<HTMLButtonElement>(
                '[data-cy=data-explorer-data-set-field-select-all]',
            )
            .click();
        fixture.detectChanges();
        expect(panel.querySelector('summary small').textContent).toContain(
            '4 of 8 fields selected',
        );

        fixture.componentRef.setInput(
            'fields',
            eventProperties.slice().reverse(),
        );
        fixture.detectChanges();
        await fixture.whenStable();
        expect(search.value).toBe('');
        expect(rows()).toHaveLength(8);
    });
});

describe('Chart query controls', () => {
    it('shows the raw limit per group when a dimension is selected', () => {
        const { fixture, panel } = setup();
        useEnglishTranslations();
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=data-explorer-group-by-assetId] input',
            )
            .click();
        fixture.detectChanges();
        expect(
            panel.querySelector('[data-cy=chart-raw-limit]').textContent,
        ).toBe('Up to 100 raw results per group');
    });

    it('rebuilds result fields on selection and mode changes, not unrelated change detection or typing a label', () => {
        const { fixture, panel, click, source } = setup();
        const provider = TestBed.inject(ChartFieldProviderService);
        const generate = vi.spyOn(provider, 'generateFieldLists');
        const label = panel.querySelector<HTMLInputElement>(
            '[data-cy=data-explorer-result-label-input-assetId]',
        );
        label.value = 'Asset';
        label.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        expect(
            panel.querySelector('[data-cy=chart-section-labels] summary')
                .textContent,
        ).toContain('Asset');
        fixture.detectChanges();
        expect(generate).not.toHaveBeenCalled();
        click('chart-deselect-fields');
        expect(
            panel.querySelector('[data-cy=chart-section-labels]'),
        ).toBeNull();
        click('data-explorer-data-set-field-select-all');
        expect(
            panel.querySelector('[data-cy=chart-section-labels] summary')
                .textContent,
        ).toContain('Asset');
        source.queryType = 'single';
        fixture.componentInstance.changeDataAggregation();
        fixture.detectChanges();
        expect(
            panel.querySelector('[data-cy=chart-section-labels]'),
        ).toBeNull();
        expect(generate).toHaveBeenCalledTimes(3);
    });

    it('starts on raw data with a visible limit, fields expanded and query collapsed', () => {
        const { fixture, panel, picker } = setup();
        useEnglishTranslations();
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
