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

import { chartDataset } from '../chart-dataset.fixture';
import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ChartConfigurationService } from '../../../../../../chart-shared/services/chart-configuration.service';
import { setupDataSettings as setup } from '../chart-data-settings.fixture';
import { By } from '@angular/platform-browser';
import { FilterSelectionPanelComponent } from './filter-selection-panel.component';

function setupFilter(options: Parameters<typeof setup>[0] = {}) {
    const context = setup(options);
    const { fixture, panel, overlay } = context;
    const choose = async (name: string) => {
        panel
            .querySelector<HTMLElement>(
                '[data-cy=design-panel-data-settings-filter-field]',
            )
            .click();
        fixture.detectChanges();
        Array.from(overlay.querySelectorAll<HTMLElement>('mat-option'))
            .find(option => option.textContent.trim() === name)
            .click();
        fixture.detectChanges();
        await fixture.whenStable();
    };

    return { ...context, choose };
}

function filterInput(panel: HTMLElement) {
    return panel.querySelector<HTMLInputElement>(
        '[data-cy=design-panel-data-settings-filter-value]',
    );
}

function spyOnRefresh() {
    return vi.spyOn(TestBed.inject(ChartConfigurationService), 'notify');
}

describe('Chart filters', () => {
    it('avoids a query for a blank filter and refreshes only once when removing a filter', () => {
        const { fixture, source, panel, click } = setup();
        const notify = spyOnRefresh();
        click('design-panel-data-settings-add-filter');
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
        const { fixture, source, panel, click, choose } = setupFilter();
        const notify = spyOnRefresh();
        click('design-panel-data-settings-add-filter');
        await choose('assetId');
        expect(notify).not.toHaveBeenCalled();
        const input = filterInput(panel);
        const editValue = (value: string) => {
            input.value = value;
            input.dispatchEvent(new Event('input'));
            input.dispatchEvent(new Event('change'));
            fixture.detectChanges();
        };
        editValue('A');
        expect(notify).toHaveBeenCalledTimes(1);
        click('design-panel-data-settings-add-filter');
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
        const notify = spyOnRefresh();
        const panel: FilterSelectionPanelComponent = fixture.debugElement.query(
            By.directive(FilterSelectionPanelComponent),
        ).componentInstance;
        panel.onFilterChange(panel.sourceConfig.queryConfig.selectedFilters[0]);
        click('design-panel-data-settings-add-filter');
        expect(notify).not.toHaveBeenCalled();
        click('chart-use-simple-filters');
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notify).toHaveBeenCalledTimes(1);
    });

    it.each(['aggregated', 'single'])(
        'keeps dimension filters editable in %s mode',
        async mode => {
            const { fixture, source, panel, click } = setup({ filters: true });
            click('chart-use-simple-filters');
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

    it('requests only the chosen dimension, shares suggestions and cancels pending requests on switch', () => {
        const { select, second, first, tags, fixture, panel } = setup({
            second: chartDataset('B', ['assetId', 'machine']),
            filters: true,
        });
        const suggestions = fixture.debugElement.query(
            By.directive(FilterSelectionPanelComponent),
        ).componentInstance.suggestions;
        const focus = () =>
            filterInput(panel).dispatchEvent(new Event('focus'));
        expect(tags).not.toHaveBeenCalled();
        const late = new Subject<Map<string, string[]>>();
        tags.mockReturnValueOnce(late);
        focus();
        focus();
        expect(tags).toHaveBeenCalledTimes(1);
        expect(tags).toHaveBeenLastCalledWith(first.elementId, ['assetId']);
        expect(late.observed).toBe(true);
        select(second);
        expect(late.observed).toBe(false);
        expect(tags).toHaveBeenCalledTimes(1);
        focus();
        focus();
        expect(tags).toHaveBeenCalledTimes(2);
        expect(tags).toHaveBeenLastCalledWith(second.elementId, ['assetId']);
        expect(suggestions.get('assetId')).toEqual([second.elementId]);
    });

    it('allows manual input and retries failed suggestions on the next focus', () => {
        const { tags, panel, source } = setup({ filters: true });
        const failed = new Subject<Map<string, string[]>>();
        tags.mockReturnValueOnce(failed);
        const input = filterInput(panel);
        input.dispatchEvent(new Event('focus'));
        failed.error(new Error('not available'));
        input.value = '007';
        input.dispatchEvent(new Event('change'));
        expect(source.queryConfig.selectedFilters[0].value).toBe('"007"');
        input.dispatchEvent(new Event('focus'));
        expect(tags).toHaveBeenCalledTimes(2);
    });

    it('updates escaping when the filter field changes without retyping the value', async () => {
        const { select, second, panel, click, source, tags, choose } =
            setupFilter({
                second: chartDataset('B', ['assetId'], ['machine']),
            });
        select(second);
        click('design-panel-data-settings-add-filter');
        await choose('assetId');
        const input = filterInput(panel);
        input.value = '007';
        input.dispatchEvent(new Event('change'));
        expect(source.queryConfig.selectedFilters[0].value).toBe('"007"');
        await choose('machine');
        expect(source.queryConfig.selectedFilters[0].value).toBe('007');
        await choose('assetId');
        expect(source.queryConfig.selectedFilters[0].value).toBe('"007"');
        expect(tags).toHaveBeenCalledTimes(1);
    });
});
