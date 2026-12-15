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
import { of } from 'rxjs';
import { SpAssetBrowserService } from '@streampipes/shared-ui';
import { By } from '@angular/platform-browser';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import { describe, expect, it, vi } from 'vitest';
import { ChartTypeService } from '../../../../chart-shared/services/chart-type.service';
import { ChartRegistry } from '../../../../chart-shared/registry/chart-registry.service';
import { ChartAppearanceSettingsComponent } from './appearance-settings/chart-appearance-settings.component';
import { ChartVisualisationSettingsComponent } from './visualisation-settings/chart-visualisation-settings.component';
import { ChartDesignerPanelComponent } from './chart-designer-panel.component';

import { FieldSelectionPanelComponent } from './data-settings/field-selection-panel/field-selection-panel.component';

describe('Chart designer', () => {
    it('lists all fields and applies bulk selection only to search matches', async () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService()],
        });
        const translator = TestBed.inject(TranslateService);
        translator.setTranslation('en', {
            '{{count}} of {{total}} fields selected':
                '{{count}} of {{total}} fields selected',
        });
        translator.use('en');
        const fixture = TestBed.createComponent(FieldSelectionPanelComponent);
        const eventProperties = Array.from({ length: 8 }, (_, i) => ({
            runtimeName: 'sensor-' + i,
        }));
        fixture.componentRef.setInput('sourceConfig', {
            queryType: 'raw',
            measure: { eventSchema: { eventProperties } },
            queryConfig: { fields: [] },
        });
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
    });

    it('edits data and chart appearance from the two designer tabs', async () => {
        const property = (runtimeName: string) => ({
            runtimeName,
            '@class':
                'org.apache.streampipes.model.schema.EventPropertyPrimitive',
            'runtimeType': 'http://www.w3.org/2001/XMLSchema#string',
            'propertyScope': 'DIMENSION_PROPERTY',
        });
        const dataset = {
            elementId: 'compressor-id',
            measureName: 'Compressor',
            eventSchema: { eventProperties: ['Area', 'Legacy'].map(property) },
        };
        const linkedDataset = {
            ...dataset,
            elementId: 'press-id',
            measureName: 'Press temperature',
            eventSchema: { eventProperties: ['Area', 'New'].map(property) },
        };
        const loadMeasure = vi.fn(() => of(linkedDataset));
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                provideRouter([]),
                provideHttpClient(),
                {
                    provide: SpAssetBrowserService,
                    useValue: {
                        assetData$: of({
                            assets: [
                                {
                                    assetId: 'line',
                                    assetName: 'Line 1',
                                    assets: [
                                        {
                                            assetId: 'press',
                                            assetName: 'Press',
                                            assetLinks: [
                                                {
                                                    linkType: 'dataset',
                                                    resourceId: 'press-id',
                                                },
                                            ],
                                        },
                                        {
                                            assetId: 'private',
                                            assetName: 'Private',
                                            assetLinks: [
                                                {
                                                    linkType: 'dataset',
                                                    resourceId: 'unavailable',
                                                },
                                            ],
                                        },
                                    ],
                                },
                            ],
                        }),
                    },
                },
                {
                    provide: DatalakeRestService,
                    useValue: {
                        getTagValues: () => of({}),
                        getMeasurementSummary: () =>
                            of({ resources: [dataset, linkedDataset] }),
                        getMeasurement: loadMeasure,
                    },
                },
            ],
        });
        const fixture = TestBed.createComponent(ChartDesignerPanelComponent);
        const widget = {
            widgetType: 'time-series-chart',
            visualizationConfig: {},
            dataConfig: {
                sourceConfigs: [
                    {
                        measureName: dataset.measureName,
                        measure: dataset,
                        queryType: 'raw',
                        queryConfig: {
                            fields: ['Area', 'Legacy'].map(runtimeName => ({
                                runtimeName,
                                selected: true,
                                numeric: false,
                            })),
                            selectedFilters: [
                                {
                                    field: { runtimeName: 'Legacy' },
                                    operator: '=',
                                    value: 'line',
                                },
                            ],
                            groupBy: [
                                {
                                    runtimeName: 'Area',
                                    selected: true,
                                    numeric: false,
                                },
                            ],
                        },
                    },
                ],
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
        fixture.componentRef.setInput('dataLakeMeasure', dataset);
        fixture.componentRef.setInput('currentlyConfiguredWidget', widget);
        fixture.detectChanges();
        await fixture.whenStable();
        const panel: HTMLElement = fixture.nativeElement;
        const tabs = Array.from(
            panel.querySelectorAll<HTMLElement>('[role=tab]'),
        );
        expect(tabs.map(tab => tab.textContent.trim())).toEqual([
            'Data',
            'Visualization',
        ]);
        const overlay = TestBed.inject(OverlayContainer).getContainerElement();
        const picker = panel.querySelector<HTMLButtonElement>(
            '[data-cy=data-explorer-select-data-set]',
        );
        picker.click();
        fixture.detectChanges();
        overlay
            .querySelector<HTMLButtonElement>(
                '[data-cy=chart-dataset-Compressor]',
            )
            .click();
        fixture.detectChanges();
        expect(loadMeasure).not.toHaveBeenCalled();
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
        tabs[1].click();
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        await expect
            .poll(() =>
                panel.querySelector('sp-echarts-widget-appearance-config'),
            )
            .toBeTruthy();
        const legend = Array.from(panel.querySelectorAll('summary')).find(
            summary => summary.textContent.includes('Legend & tooltip'),
        );
        legend.click();
        legend.closest('details').querySelector('input').click();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(widget.baseAppearanceConfig.chartAppearance.showLegend).toBe(
            false,
        );
        expect(legend.textContent).toContain('Legend off');
        const repair = panel.querySelector<HTMLButtonElement>(
            '[data-cy=chart-choose-fields]',
        );
        expect(repair.parentElement.textContent).toContain(
            'Select at least one numeric field',
        );
        repair.click();
        fixture.detectChanges();
        await fixture.whenStable();
        await expect
            .poll(() =>
                panel
                    .querySelector('sp-field-selection-panel details')
                    ?.hasAttribute('open'),
            )
            .toBe(true);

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
                .find(dataset => dataset.elementId === 'press-id'),
        );
        fixture.detectChanges();
        expect(changed).toHaveBeenCalledTimes(2);
        expect(tabs[1].getAttribute('aria-disabled')).not.toBe('true');
    });

    it('previews registered chart types and only changes the chart on selection', async () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService(), provideHttpClient()],
        });
        const registry = TestBed.inject(ChartRegistry);
        const notify = vi.spyOn(TestBed.inject(ChartTypeService), 'notify');
        const overlay = TestBed.inject(OverlayContainer).getContainerElement();
        const fixture = TestBed.createComponent(
            ChartVisualisationSettingsComponent,
        );
        const widget = {
            elementId: 'example',
            widgetType: 'table',
            dataConfig: { sourceConfigs: [] },
            visualizationConfig: {},
            baseAppearanceConfig: {},
        };
        fixture.componentRef.setInput('currentlyConfiguredWidget', widget);
        fixture.detectChanges();
        const panel: HTMLElement = fixture.nativeElement;
        const trigger = panel.querySelector<HTMLButtonElement>(
            '[data-cy=data-explorer-select-visualization-type]',
        );
        const open = async () => {
            trigger.focus();
            trigger.click();
            fixture.detectChanges();
            await fixture.whenStable();
            expect(trigger.getAttribute('aria-expanded')).toBe('true');
        };
        await open();
        expect(overlay.querySelectorAll('[aria-pressed]')).toHaveLength(
            registry.getAvailableChartTemplates().length,
        );
        const current = overlay.querySelector<HTMLButtonElement>(
            '[aria-pressed=true]',
        );
        expect(current.getAttribute('data-cy')).toBe('select-widget-table');
        current.dispatchEvent(
            new KeyboardEvent('keydown', { key: 'End', bubbles: true }),
        );
        fixture.detectChanges();
        const last = registry.getAvailableChartTemplates().slice(-1)[0];
        expect(
            overlay.querySelector('.option-description').textContent.trim(),
        ).toBe(last.description);
        expect(widget.widgetType).toBe('table');
        current.click();
        fixture.detectChanges();
        expect(trigger.getAttribute('aria-expanded')).toBe('false');
        expect(notify).not.toHaveBeenCalled();
        await open();
        overlay
            .querySelector<HTMLButtonElement>('[data-cy=select-widget-gauge]')
            .click();
        fixture.detectChanges();
        expect(widget.widgetType).toBe('gauge');
        expect(trigger.textContent).toContain('Gauge');
        const appearance = panel.querySelector(
            'sp-echarts-widget-appearance-config',
        );
        expect(appearance.textContent).not.toContain('Legend');
        expect(appearance.textContent).not.toContain('Show legend');
        expect(appearance.textContent).toContain('Show tooltip');
        expect(notify).toHaveBeenCalledExactlyOnceWith({
            widgetId: 'example',
            newWidgetTypeId: 'gauge',
        });
        expect(overlay.querySelector('[role=dialog]')).toBeNull();
    });

    it('opens the theme color in an overlay and applies presets only after selection', async () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService()],
        });
        const fixture = TestBed.createComponent(
            ChartAppearanceSettingsComponent,
        );
        const appearance = { backgroundColor: 'var(--color-bg-0)' };
        fixture.componentRef.setInput('appearanceConfig', appearance);
        fixture.detectChanges();
        const panel: HTMLElement = fixture.nativeElement;
        panel.querySelector('summary').click();
        panel
            .querySelectorAll<HTMLInputElement>('input[type=radio]')[1]
            .click();
        fixture.detectChanges();
        const button = panel.querySelector<HTMLButtonElement>(
            'sp-chart-color-picker button',
        );
        button.querySelector<HTMLElement>('.swatch').style.backgroundColor =
            'rgb(18, 52, 86)';
        button.click();
        fixture.detectChanges();
        await fixture.whenStable();
        const overlay = TestBed.inject(OverlayContainer).getContainerElement();
        expect(overlay.querySelector('[role=dialog]')).toBeTruthy();
        expect(
            Array.from(overlay.querySelectorAll('input'), input => input.value),
        ).toContain('#123456');
        expect(appearance.backgroundColor).toBe('var(--color-bg-0)');
        overlay.querySelector<HTMLElement>('.preset-color').click();
        fixture.detectChanges();
        expect(appearance.backgroundColor.toLowerCase()).toBe('#39b54a');
        overlay.querySelector<HTMLElement>('.cdk-overlay-backdrop').click();
        fixture.detectChanges();
        expect(overlay.querySelector('[role=dialog]')).toBeNull();
    });

    it('keeps shared colors and the registered editors available when changing chart types', async () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService(), provideHttpClient()],
        });
        const registry = TestBed.inject(ChartRegistry);
        const fixture = TestBed.createComponent(
            ChartVisualisationSettingsComponent,
        );
        const properties = [
            { runtimeName: 'temperature', type: 'double' },
            { runtimeName: 'pressure', type: 'double' },
            { runtimeName: 'running', type: 'boolean' },
            {
                runtimeName: 'frame',
                type: 'string',
                semanticType: 'https://image.com',
            },
        ];
        const source = {
            measureName: 'Compressor',
            measure: {
                eventSchema: {
                    eventProperties: properties.map(property => ({
                        '@class':
                            'org.apache.streampipes.model.schema.EventPropertyPrimitive',
                        'runtimeName': property.runtimeName,
                        'runtimeType':
                            'http://www.w3.org/2001/XMLSchema#' + property.type,
                        'semanticType': property.semanticType,
                    })),
                },
            },
            queryType: 'raw',
            queryConfig: {
                fields: properties.map(({ runtimeName }) => ({
                    runtimeName,
                    selected: true,
                })),
                groupBy: [],
            },
        };
        const appearanceConfig = { textColor: '#123456' };
        for (const chart of registry.getAvailableChartTemplates()) {
            fixture.componentRef.setInput('currentlyConfiguredWidget', {
                widgetType: chart.id,
                dataConfig: { sourceConfigs: [source] },
                visualizationConfig: {},
                baseAppearanceConfig: appearanceConfig,
            });
            fixture.detectChanges();
            await fixture.whenStable();
            expect(
                fixture.debugElement.query(
                    By.directive(ChartAppearanceSettingsComponent),
                ).componentInstance.appearanceConfig,
            ).toBe(appearanceConfig);
            const panel = fixture.nativeElement as HTMLElement;
            const summaries = Array.from(
                panel.querySelectorAll('details > summary'),
            );
            expect(summaries[0]?.closest('details').open, chart.id).toBe(true);
            for (const summary of summaries) {
                expect(
                    summary.querySelector('strong').textContent.trim(),
                    chart.id,
                ).not.toBe('Settings');
                if (summary.querySelector('[sectionPreview]')) {
                    expect(chart.id).toBe('progress-bar');
                    expect(
                        summary.querySelectorAll('[sectionPreview] [role=img]'),
                    ).toHaveLength(2);
                    expect(summary.textContent).not.toMatch(/rgba|#/);
                    continue;
                }
                const description = summary
                    .querySelector('small')
                    ?.textContent.trim();
                expect(description, chart.id).toBeTruthy();
                expect(description, chart.id).not.toMatch(/undefined|null/);
            }
            if (chart.widgetConfigurationComponent) {
                expect(
                    fixture.debugElement.query(
                        By.directive(chart.widgetConfigurationComponent),
                    ),
                    chart.id,
                ).toBeTruthy();
            }
            if (chart.widgetAppearanceConfigurationComponent) {
                expect(
                    fixture.debugElement.query(
                        By.directive(
                            chart.widgetAppearanceConfigurationComponent,
                        ),
                    ).componentInstance.appearanceConfig,
                    chart.id,
                ).toBe(appearanceConfig);
            }
        }
        expect(appearanceConfig.textColor).toBe('#123456');
    });
});
