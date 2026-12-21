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
import { provideTranslateService } from '@ngx-translate/core';
import { describe, expect, it, vi } from 'vitest';
import { ChartTypeService } from '../../../../../chart-shared/services/chart-type.service';
import { ChartRegistry } from '../../../../../chart-shared/registry/chart-registry.service';
import { ChartAppearanceSettingsComponent } from '../appearance-settings/chart-appearance-settings.component';
import { ChartVisualisationSettingsComponent } from './chart-visualisation-settings.component';

function setupVisualization() {
    TestBed.configureTestingModule({
        providers: [provideTranslateService(), provideHttpClient()],
    });
    return {
        registry: TestBed.inject(ChartRegistry),
        fixture: TestBed.createComponent(ChartVisualisationSettingsComponent),
    };
}

describe('Visualization settings', () => {
    it('previews registered chart types and only changes the chart on selection', async () => {
        const { fixture, registry } = setupVisualization();
        const notify = vi.spyOn(TestBed.inject(ChartTypeService), 'notify');
        const overlay = TestBed.inject(OverlayContainer).getContainerElement();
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
        const { fixture, registry } = setupVisualization();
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
