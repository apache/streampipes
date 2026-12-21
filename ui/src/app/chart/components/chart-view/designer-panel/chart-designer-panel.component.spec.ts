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
import { provideRouter } from '@angular/router';
import { DatalakeRestService } from '@streampipes/platform-services';
import { of, Subject } from 'rxjs';
import { SpAssetBrowserService } from '@streampipes/shared-ui';
import { provideTranslateService } from '@ngx-translate/core';
import { describe, expect, it, vi } from 'vitest';
import { ChartDesignerPanelComponent } from './chart-designer-panel.component';
import {
    chartDataset,
    selectedDimension,
} from './data-settings/chart-dataset.fixture';

function linkedAsset(assetName: string, resourceId: string) {
    return {
        assetId: assetName.toLowerCase(),
        assetName,
        assetLinks: [{ linkType: 'dataset', resourceId }],
    };
}

async function setupDesigner(newChart = false) {
    const dataset = chartDataset('Compressor', ['Area', 'Legacy']);
    const linkedDataset = chartDataset('Press temperature', ['Area', 'New']);
    const summary = new Subject<{ resources: (typeof dataset)[] }>();
    const loadMeasure = vi.fn((id: string) =>
        of(id === dataset.elementId ? dataset : linkedDataset),
    );
    const line = {
        assetId: 'line',
        assetName: 'Line 1',
        assets: [
            linkedAsset('Press', linkedDataset.elementId),
            linkedAsset('Private', 'unavailable'),
        ],
    };
    TestBed.configureTestingModule({
        providers: [
            provideTranslateService(),
            provideRouter([]),
            provideHttpClient(),
            {
                provide: SpAssetBrowserService,
                useValue: { assetData$: of({ assets: [line] }) },
            },
            {
                provide: DatalakeRestService,
                useValue: {
                    getMeasurementSummary: () => summary,
                    getMeasurement: loadMeasure,
                },
            },
        ],
    });
    const fixture = TestBed.createComponent(ChartDesignerPanelComponent);
    const created = vi.fn();
    fixture.componentInstance.defaultWidgetCreated.subscribe(created);
    const queryConfig = {
        fields: ['Area', 'Legacy'].map(selectedDimension),
        selectedFilters: [
            { field: { runtimeName: 'Legacy' }, operator: '=', value: 'line' },
        ],
        groupBy: [selectedDimension('Area')],
    };
    const source = {
        measureName: dataset.measureName,
        measure: dataset,
        queryType: 'raw',
        queryConfig,
    };
    const widget = {
        widgetType: newChart ? undefined : 'time-series-chart',
        visualizationConfig: {},
        dataConfig: {
            sourceConfigs: newChart ? [] : [source],
            ignoreMissingValues: false,
        },
        baseAppearanceConfig: {
            chartAppearance: {
                showLegend: true,
                showTooltip: true,
                showToolbox: true,
            },
        },
    };
    fixture.componentRef.setInput('currentlyConfiguredWidget', widget);
    fixture.detectChanges();
    summary.next({ resources: [dataset, linkedDataset] });
    fixture.detectChanges();
    await fixture.whenStable();
    const panel: HTMLElement = fixture.nativeElement;
    const tabs = Array.from(panel.querySelectorAll<HTMLElement>('[role=tab]'));
    const overlay = TestBed.inject(OverlayContainer).getContainerElement();
    const picker = panel.querySelector<HTMLButtonElement>(
        '[data-cy=data-explorer-select-data-set]',
    );
    const openVisualization = async () => {
        tabs[1].click();
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        await expect
            .poll(() => panel.querySelector('sp-chart-type-picker'))
            .toBeTruthy();
    };
    return {
        fixture,
        widget,
        panel,
        tabs,
        picker,
        overlay,
        created,
        loadMeasure,
        linkedDataset,
        openVisualization,
    };
}

describe('Chart designer', () => {
    it('initializes the default table once, even when the dataset changes', async () => {
        const { fixture, created, widget, picker, overlay } =
            await setupDesigner(true);
        expect(widget.widgetType).toBe('table');
        expect(created).toHaveBeenCalledTimes(1);
        expect(
            widget.dataConfig.sourceConfigs[0].queryConfig.groupBy,
        ).toHaveLength(2);
        picker.click();
        fixture.detectChanges();
        overlay
            .querySelector<HTMLButtonElement>(
                '[data-cy="chart-dataset-Press temperature"]',
            )
            .click();
        fixture.detectChanges();
        expect(widget.dataConfig.sourceConfigs[0].measureName).toBe(
            'Press temperature',
        );
        expect(created).toHaveBeenCalledTimes(1);
    });

    it('keeps the existing chart when reselecting the active dataset', async () => {
        const { fixture, picker, overlay, loadMeasure, created } =
            await setupDesigner();
        picker.click();
        fixture.detectChanges();
        overlay
            .querySelector<HTMLButtonElement>(
                '[data-cy=chart-dataset-Compressor]',
            )
            .click();
        fixture.detectChanges();
        expect(loadMeasure).not.toHaveBeenCalled();
        expect(created).not.toHaveBeenCalled();
    });

    it('offers only accessible asset datasets and preserves compatible selections on switch', async () => {
        const { fixture, picker, overlay, widget, panel } =
            await setupDesigner();
        picker.click();
        fixture.detectChanges();
        overlay
            .querySelector<HTMLButtonElement>('[data-cy=chart-browse-assets]')
            .click();
        fixture.detectChanges();
        const options = Array.from(
            overlay.querySelectorAll<HTMLButtonElement>(
                '[data-cy=chart-asset-option]',
            ),
        );
        expect(options.map(option => option.textContent.trim())).toEqual([
            'Line 1',
            'Line 1 / Press',
        ]);
        options[0].click();
        fixture.detectChanges();
        const result = overlay.querySelector<HTMLButtonElement>(
            '[data-cy="chart-asset-dataset-Press temperature"]',
        );
        expect(result.textContent).toContain('Press temperature');
        expect(result.textContent).toContain('Line 1 / Press');
        expect(widget.dataConfig.sourceConfigs[0].measureName).toBe(
            'Compressor',
        );
        result.click();
        fixture.detectChanges();
        expect(widget.dataConfig.sourceConfigs[0].measureName).toBe(
            'Press temperature',
        );
        expect(picker.getAttribute('aria-expanded')).toBe('false');
        const query = widget.dataConfig.sourceConfigs[0].queryConfig;
        expect(
            query.fields
                .filter(field => field.selected)
                .map(field => field.runtimeName),
        ).toEqual(['Area']);
        expect(
            query.groupBy
                .filter(field => field.selected)
                .map(field => field.runtimeName),
        ).toEqual(['Area']);
        expect(query.selectedFilters).toHaveLength(0);
        expect(panel.querySelector('sp-alert-banner').textContent).toContain(
            'Legacy',
        );
    });

    it('exposes data and visualization tabs and updates missing-value handling', async () => {
        const { tabs, panel, widget } = await setupDesigner();
        expect(tabs.map(tab => tab.textContent.trim())).toEqual([
            'Data',
            'Visualization',
        ]);
        const advanced = panel.querySelector<HTMLElement>(
            '[data-cy=chart-section-advanced] summary',
        );
        advanced.click();
        panel
            .querySelector<HTMLInputElement>(
                '[data-cy=data-explorer-ignore-missing-values-checkbox] input',
            )
            .click();
        expect(widget.dataConfig.ignoreMissingValues).toBe(true);
    });

    it('updates legend settings from the visualization tab', async () => {
        const { panel, widget, fixture, openVisualization } =
            await setupDesigner();
        await openVisualization();
        const legend = panel.querySelector<HTMLElement>(
            'sp-echarts-widget-appearance-config summary',
        );
        legend.click();
        legend.closest('details').querySelector('input').click();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(widget.baseAppearanceConfig.chartAppearance.showLegend).toBe(
            false,
        );
        expect(legend.textContent).toContain('Legend off');
    });

    it('returns to the fields section from an invalid chart configuration', async () => {
        const { panel, fixture, openVisualization, tabs } =
            await setupDesigner();
        const fields = panel.querySelector<HTMLDetailsElement>(
            'sp-field-selection-panel details',
        );
        fields.open = false;
        await openVisualization();
        const repair = panel.querySelector<HTMLButtonElement>(
            '[data-cy=chart-choose-fields]',
        );
        expect(repair.parentElement.textContent).toContain(
            'Select at least one numeric field',
        );
        repair.click();
        fixture.detectChanges();
        await fixture.whenStable();
        await expect.poll(() => fields.open).toBe(true);
        expect(tabs[0].getAttribute('aria-selected')).toBe('true');
    });

    it('disables visualization until a cleared dataset is replaced', async () => {
        const { fixture, panel, tabs, linkedDataset } = await setupDesigner();
        const changed = vi.fn();
        fixture.componentInstance.datasetChanged.subscribe(changed);
        const data = fixture.componentInstance.dataSettingsPanel;
        data.clearMeasure(data.sourceConfig);
        fixture.detectChanges();
        expect(changed).toHaveBeenCalledTimes(1);
        expect(tabs[1].getAttribute('aria-disabled')).toBe('true');
        expect(
            panel.querySelector('sp-chart-visualisation-settings'),
        ).toBeNull();
        data.loadMeasurement(
            data
                .availableDatasets()
                .find(dataset => dataset.elementId === linkedDataset.elementId),
        );
        fixture.detectChanges();
        expect(changed).toHaveBeenCalledTimes(2);
        expect(tabs[1].getAttribute('aria-disabled')).not.toBe('true');
    });
});
