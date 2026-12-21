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

import { chartDataset } from './chart-dataset.fixture';
import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ChartConfigurationService } from '../../../../../chart-shared/services/chart-configuration.service';
import { setupDataSettings as setup } from './chart-data-settings.fixture';

describe('Chart dataset changes', () => {
    it('initializes missing fields in older saved charts', () => {
        const { source } = setup({ initialFields: 'missing' });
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
            second: chartDataset('B', ['assetId', 'machine']),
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
        click('chart-undo-dataset');
        expect(source.queryConfig.resultLabelOverrides).toEqual(original);
        expect(
            source.queryConfig.resultLabelOverrides['causeCategoryLevel1:0'],
        ).toBe('Cause');
    });

    it('replaces untouched defaults without reporting lost selections', () => {
        const { select, second, notice, source } = setup({
            initialFields: 'automatic',
        });
        select(second);
        expect(notice()).toBeNull();
        expect(source.queryConfig.fields).toMatchObject([
            { runtimeName: 'machine', selected: true },
        ]);
    });

    it('reports explicit field edits even if the initial selection was automatic', async () => {
        const { select, second, notice, panel, fixture } = setup({
            initialFields: 'automatic',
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
                initialFields: 'automatic',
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
        click('chart-dismiss-changes');
        expect(notice()).toBeNull();

        select(first);
        const group = panel.querySelector('[data-cy=chart-section-group]');
        expect(group.querySelectorAll('mat-checkbox')).toHaveLength(2);
        expect(group.querySelector('sp-field-selection-actions')).toBeTruthy();
        expect(group.querySelector('input:checked')).toBeNull();
    });

    it('shows grouping only for dimensions, even when they are not selected as fields', () => {
        const { select, second, panel } = setup({
            second: chartDataset('B', ['assetId', 'machine']),
        });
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
            initialFields: 'automatic',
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
        click('chart-review-group');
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
        click('chart-review-fields');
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
            second: chartDataset('B', ['assetId', 'machine']),
        });
        second.eventSchema.eventProperties[0].semanticType = 'changed';
        select(second);
        expect(notice().textContent).toContain('Semantic type changed');
        expect(
            source.queryConfig.fields.find(f => f.runtimeName === 'assetId')
                .selected,
        ).toBe(true);
        const before = structuredClone(source.queryConfig);
        click('chart-dismiss-changes');
        select(second);
        expect(notice()).toBeNull();
        expect(source.queryConfig).toEqual(before);
    });

    it('explains fallback and can restore the whole query and mappings', () => {
        const {
            select,
            second,
            source,
            widget,
            notice,
            click,
            panel,
            expression,
        } = setup({
            filters: true,
            second: chartDataset('B', ['assetId', 'machine']),
        });
        const configuration = TestBed.inject(ChartConfigurationService);
        const refresh = vi.spyOn(configuration, 'notify');
        select(second);
        expect(source.datasetId).toBe(second.elementId);
        expect(refresh.mock.lastCall?.[0].datasetChange).toBe('switch');
        expect(source.queryConfig.filterExpression).toBeUndefined();
        expect(notice().textContent).toContain('Simple filters now apply');
        click('chart-review-filters');
        expect(
            panel.querySelector<HTMLDetailsElement>(
                'sp-filter-selection-panel details',
            ).open,
        ).toBe(true);
        widget.visualizationConfig.selectedColumns = [];
        click('chart-undo-dataset');
        TestBed.tick();
        expect(refresh.mock.lastCall?.[0].datasetChange).toBe('restore');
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
        click('chart-review-filters');
        click('design-panel-data-settings-add-filter');
        expect(notice()).toBeNull();
    });

    it('does not warn about a discarded draft or treat it as an active filter', () => {
        const { source, select, second, notice, click } = setup({
            initialFields: 'automatic',
        });
        click('design-panel-data-settings-add-filter');
        source.queryConfig.selectedFilters[0].field = {
            runtimeName: 'assetId',
        };
        select(second);
        expect(source.queryConfig.selectedFilters).toEqual([]);
        expect(notice()).toBeNull();
    });
});
