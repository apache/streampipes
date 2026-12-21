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

import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { DataType } from '@streampipes/platform-services';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ChartRegistry } from '../../registry/chart-registry.service';
import { ColorMappingOptionsConfigComponent } from '../chart-config/color-mapping-options-config/color-mapping-options-config.component';
import { SpHistogramChartWidgetConfigComponent } from './histogram/config/histogram-chart-widget-config.component';
import { MapWidgetConfigComponent } from './map/config/map-widget-config.component';
import { TrafficLightWidgetConfigComponent } from './traffic-light/config/traffic-light-widget-config.component';
import { StatusWidgetConfigComponent } from './status/config/status-widget-config.component';
import { StatusWidgetComponent } from './status/status-widget.component';
import { SpValueHeatmapWidgetConfigComponent } from './value-heatmap/config/value-heatmap-chart-widget-config.component';

function widget(visualizationConfig = {}) {
    const fields = ['speed', 'active', 'ready'].map((runtimeName, index) => ({
        runtimeName,
        'selected': true,
        'aggregations': index === 0 ? ['MEAN', 'MAX'] : ['LAST'],
        '@class': 'org.apache.streampipes.model.schema.EventPropertyPrimitive',
        'runtimeType': index === 0 ? DataType.DOUBLE : DataType.BOOLEAN,
    }));
    return {
        visualizationConfig,
        dataConfig: {
            sourceConfigs: [
                {
                    measureName: 'machine',
                    measure: { eventSchema: { eventProperties: fields } },
                    queryType: 'raw',
                    queryConfig: { fields },
                },
            ],
        },
    };
}

function edit(input: HTMLInputElement, value: string) {
    input.value = value;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('blur'));
}

describe('Chart settings', () => {
    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                provideHttpClient(),
                { provide: ChartRegistry, useValue: {} },
            ],
        });
    });

    it('toggles custom mappings through the checkbox label', async () => {
        const fixture = TestBed.createComponent(
            ColorMappingOptionsConfigComponent,
        );
        fixture.componentRef.setInput('showCustomColorMapping', false);
        fixture.detectChanges();
        await fixture.whenStable();
        const panel: HTMLElement = fixture.nativeElement;
        const label =
            panel.querySelector<HTMLLabelElement>('mat-checkbox label');
        expect(label.textContent).toContain('Add custom color mapping');
        label.click();
        fixture.detectChanges();
        expect(panel.querySelector('button.small-button')).toBeTruthy();
        label.click();
        fixture.detectChanges();
        expect(panel.querySelector('button.small-button')).toBeNull();
    });

    it('distinguishes aggregations of the same field in the map summary', () => {
        const fixture = TestBed.createComponent(MapWidgetConfigComponent);
        const model = widget();
        model.dataConfig.sourceConfigs[0].queryType = 'aggregated';
        fixture.componentRef.setInput('currentlyConfiguredWidget', model);
        fixture.detectChanges();
        expect(
            fixture.nativeElement
                .querySelector('summary small')
                .textContent.trim(),
        ).toBe('speed · MEAN / speed · MAX');
    });

    it('keeps warning text below the input and updates it when the limit changes', () => {
        const fixture = TestBed.createComponent(
            TrafficLightWidgetConfigComponent,
        );
        fixture.componentRef.setInput(
            'currentlyConfiguredWidget',
            widget({ selectedThreshold: 100, selectedWarningRange: 10 }),
        );
        fixture.detectChanges();
        const hint: HTMLElement = fixture.nativeElement.querySelector(
            '.warning-range-info',
        );
        expect(hint.closest('mat-form-field')).toBeNull();
        expect(hint.textContent).toContain('90 to 100');
        fixture.componentInstance.selectUpperLimit(false);
        fixture.detectChanges();
        expect(hint.textContent).toContain('100 to 110');
    });

    it('keeps whole histogram bin counts and allows decimal range limits', () => {
        const fixture = TestBed.createComponent(
            SpHistogramChartWidgetConfigComponent,
        );
        fixture.componentRef.setInput(
            'currentlyConfiguredWidget',
            widget({ autoBin: false, autoDomain: false }),
        );
        fixture.detectChanges();
        const panel: HTMLElement = fixture.nativeElement;
        const [bins, minimum, maximum] = Array.from(
            panel.querySelectorAll<HTMLInputElement>('mat-form-field input'),
        );
        edit(bins, '15');
        edit(minimum, '-2.5');
        edit(maximum, '20.75');
        edit(bins, '1.5');
        edit(bins, '0');
        edit(minimum, '');
        expect(bins.value).toBe('15');
        expect(minimum.value).toBe('-2.5');
        expect(
            fixture.componentInstance.currentlyConfiguredWidget
                .visualizationConfig,
        ).toMatchObject({
            numberOfBins: 15,
            domainMin: -2.5,
            domainMax: 20.75,
        });
    });

    it('publishes the new numeric value before refreshing and skips invalid edits', () => {
        const fixture = TestBed.createComponent(StatusWidgetConfigComponent);
        fixture.componentRef.setInput('currentlyConfiguredWidget', widget());
        fixture.detectChanges();
        const status = fixture.componentInstance;
        const config = status.currentlyConfiguredWidget.visualizationConfig;
        const changes: number[] = [];
        vi.spyOn(status, 'triggerViewRefresh').mockImplementation(() => {
            changes.push(config.selectedInterval);
        });
        const input = fixture.nativeElement.querySelector('input[type=number]');
        edit(input, '1.25');
        edit(input, '-1');
        edit(input, '');
        expect(input.value).toBe('1.25');
        edit(input, '0');
        expect(changes).toEqual([1.25, 0]);
    });

    it('restores the last positive heatmap resolution after invalid edits', () => {
        const fixture = TestBed.createComponent(
            SpValueHeatmapWidgetConfigComponent,
        );
        fixture.componentRef.setInput('currentlyConfiguredWidget', widget());
        fixture.detectChanges();
        const input: HTMLInputElement = fixture.nativeElement.querySelector(
            'mat-form-field input',
        );
        edit(input, '0.25');
        edit(input, '0');
        edit(input, '');
        expect(input.value).toBe('0.25');
        expect(
            fixture.componentInstance.currentlyConfiguredWidget
                .visualizationConfig.resolution,
        ).toBe(0.25);
    });

    it('defaults to numeric status and tracks only available Boolean fields', async () => {
        const fixture = TestBed.createComponent(StatusWidgetConfigComponent);
        const model = widget();
        fixture.componentRef.setInput('currentlyConfiguredWidget', model);
        fixture.detectChanges();
        await fixture.whenStable();
        fixture.detectChanges();
        const status = fixture.componentInstance;
        const config = status.currentlyConfiguredWidget.visualizationConfig;
        const panel: HTMLElement = fixture.nativeElement;
        const radios =
            panel.querySelectorAll<HTMLInputElement>('input[type=radio]');
        expect(radios[0].checked).toBe(true);
        expect(config.selectedBooleanFieldToObserve.runtimeName).toBe('active');
        const interval =
            panel.querySelector<HTMLInputElement>('input[type=number]');
        edit(interval, '2.5');
        edit(interval, '-1');
        expect(config.selectedInterval).toBe(2.5);
        expect(interval.value).toBe('2.5');
        radios[1].click();
        fixture.detectChanges();
        expect(config.selectedDataType).toBe('boolean');
        status.selectBooleanFieldToObserve(
            status.fieldProvider.booleanFields[1],
        );
        status.triggerDataRefresh();
        expect(config.selectedBooleanFieldToObserve.runtimeName).toBe('ready');
        const fields = model.dataConfig.sourceConfigs[0].queryConfig.fields;
        fields[2].selected = false;
        status.triggerDataRefresh();
        expect(config.selectedBooleanFieldToObserve.runtimeName).toBe('active');
        fields[1].selected = false;
        status.triggerDataRefresh();
        fixture.detectChanges();
        expect(radios[1].disabled).toBe(true);
        expect(config.selectedBooleanFieldToObserve).toBeUndefined();
    });

    it.each(['aggregated', 'single'])(
        'only offers Boolean results for %s status rules',
        mode => {
            const fixture = TestBed.createComponent(
                StatusWidgetConfigComponent,
            );
            const model = widget({
                selectedDataType: 'boolean',
                selectedBooleanFieldToObserve: { fullDbName: 'count_active' },
            });
            const source = model.dataConfig.sourceConfigs[0];
            source.queryType = mode;
            source.queryConfig.fields[1].aggregations = ['COUNT', 'SUM'];
            source.queryConfig.fields[2].aggregations = [
                'FIRST',
                'LAST',
                'MODE',
            ];
            fixture.componentRef.setInput('currentlyConfiguredWidget', model);
            fixture.detectChanges();
            const status = fixture.componentInstance;
            const config = status.currentlyConfiguredWidget.visualizationConfig;
            expect(
                status.fieldProvider.booleanFields.map(
                    field => field.fullDbName,
                ),
            ).toEqual(['first_ready', 'last_ready', 'mode_ready']);
            expect(
                status.fieldProvider.numericFields.map(
                    field => field.fullDbName,
                ),
            ).toContain('count_active');
            expect(config.selectedBooleanFieldToObserve.fullDbName).toBe(
                'first_ready',
            );
            source.queryConfig.fields[2].selected = false;
            status.triggerDataRefresh();
            fixture.detectChanges();
            expect(config.selectedBooleanFieldToObserve).toBeUndefined();
            expect(
                fixture.nativeElement.querySelector('input[value=boolean]')
                    .disabled,
            ).toBe(true);
        },
    );

    it('does not light up for a numeric result in a saved Boolean rule', () => {
        const fixture = TestBed.createComponent(StatusWidgetComponent);
        const status = fixture.componentInstance;
        const config = {
            selectedDataType: 'boolean',
            selectedMappingGreenTrue: true,
            selectedBooleanFieldToObserve: { fullDbName: 'count_active' },
        };
        fixture.componentRef.setInput('dataExplorerWidget', widget(config));
        status.header = ['time', 'count_active'];
        status.row = [[123, 5]];
        status.refreshView();
        expect(status.active).toBeUndefined();
        config.selectedMappingGreenTrue = false;
        status.row = [[123, 0]];
        status.refreshView();
        expect(status.active).toBeUndefined();
    });

    it('refreshes the status light when the Boolean selection changes without reloading data', () => {
        const fixture = TestBed.createComponent(StatusWidgetComponent);
        const status = fixture.componentInstance;
        const config = {
            selectedDataType: 'boolean',
            selectedMappingGreenTrue: true,
            selectedBooleanFieldToObserve: { fullDbName: 'active' },
        };
        fixture.componentRef.setInput('dataExplorerWidget', widget(config));
        status.header = ['time', 'active', 'last_ready'];
        status.row = [[123, true, false]];
        status.refreshView();
        expect(status.active).toBe(true);
        config.selectedBooleanFieldToObserve = { fullDbName: 'last_ready' };
        status.refreshView();
        expect(status.active).toBe(false);
        config.selectedBooleanFieldToObserve = { fullDbName: 'removed' };
        config.selectedMappingGreenTrue = false;
        status.refreshView();
        expect(status.active).toBeUndefined();
        config.selectedBooleanFieldToObserve = { fullDbName: 'last_ready' };
        status.refreshView();
        expect(status.active).toBe(true);
        status.row = [[123, true, 'TRUE']];
        status.refreshView();
        expect(status.active).toBe(false);
    });
});
