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
import { provideRouter } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { DatalakeRestService } from '@streampipes/platform-services';
import { SpAssetBrowserService } from '@streampipes/shared-ui';
import { NEVER, of, Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ChartViewComponent } from './chart-view.component';
import { ChartDesignerPanelComponent } from './designer-panel/chart-designer-panel.component';

function dataset(name: string) {
    return {
        elementId: 'id-' + name,
        measureName: name,
        eventSchema: {
            eventProperties: [
                {
                    '@class':
                        'org.apache.streampipes.model.schema.EventPropertyPrimitive',
                    'runtimeName': name,
                    'runtimeType': 'http://www.w3.org/2001/XMLSchema#double',
                    'propertyScope': 'MEASUREMENT_PROPERTY',
                },
            ],
        },
    };
}

function setup() {
    const power = dataset('power');
    const speed = dataset('speed');
    const pending = new Subject<typeof speed>();
    TestBed.configureTestingModule({
        providers: [
            provideHttpClient(),
            provideRouter([]),
            provideTranslateService(),
            {
                provide: SpAssetBrowserService,
                useValue: { assetData$: of({ assets: [] }) },
            },
            {
                provide: DatalakeRestService,
                useValue: {
                    getMeasurementSummary: () =>
                        of({ resources: [power, speed] }),
                    getMeasurement: () => pending,
                    getTagValues: () => of({}),
                },
            },
        ],
    });
    const dataView = {
        elementId: 'chart',
        widgetType: 'gauge',
        baseAppearanceConfig: {},
        visualizationConfig: {},
        dataConfig: {
            sourceConfigs: [
                {
                    datasetId: power.elementId,
                    measureName: power.measureName,
                    measure: power,
                    queryType: 'raw',
                    queryConfig: {
                        fields: [],
                        selectedFilters: [],
                        groupBy: [],
                    },
                },
            ],
        },
    };
    const fixture = TestBed.createComponent(ChartDesignerPanelComponent);
    fixture.componentRef.setInput('currentlyConfiguredWidget', dataView);
    fixture.detectChanges();
    const settings = fixture.componentInstance.dataSettingsPanel;
    settings.triggerDataRefresh();
    const updateChart = vi.fn(() => NEVER);
    const downloadDataAsFile = vi.fn();
    const view = Object.assign(Object.create(ChartViewComponent.prototype), {
        dataView,
        designerPanel: fixture.componentInstance,
        dataViewService: { updateChart },
        dataExplorerSharedService: { downloadDataAsFile },
    }) as ChartViewComponent;
    const switchDataset = () => {
        settings.loadMeasurement(
            settings
                .availableDatasets()
                .find(d => d.elementId === speed.elementId),
        );
        fixture.detectChanges();
    };
    return {
        fixture,
        view,
        settings,
        pending,
        speed,
        switchDataset,
        updateChart,
        downloadDataAsFile,
    };
}

describe('Chart view dataset changes', () => {
    it('blocks saving and downloading until the selected dataset is active', async () => {
        const {
            view,
            pending,
            speed,
            switchDataset,
            updateChart,
            downloadDataAsFile,
        } = setup();
        expect(view.canSaveChart).toBe(true);
        switchDataset();
        expect(view.canSaveChart).toBe(false);
        view.saveDataView();
        view.downloadDataAsFile();
        expect(updateChart).not.toHaveBeenCalled();
        expect(downloadDataAsFile).not.toHaveBeenCalled();

        pending.next(speed);
        expect(view.canSaveChart).toBe(false);
        await expect.poll(() => view.canSaveChart).toBe(true);
        view.saveDataView();
        view.downloadDataAsFile();
        const activeChart = expect.objectContaining({
            dataConfig: expect.objectContaining({
                sourceConfigs: [
                    expect.objectContaining({ datasetId: speed.elementId }),
                ],
            }),
        });
        expect(updateChart).toHaveBeenCalledWith(activeChart);
        expect(downloadDataAsFile).toHaveBeenCalledWith(
            view.timeSettings,
            activeChart,
        );
    });

    it('allows the previous dataset again after a failed switch', () => {
        const { view, switchDataset, pending, settings } = setup();
        switchDataset();
        pending.error(new Error('unavailable'));
        expect(settings.selectedDataset?.elementId).toBe('id-power');
        expect(view.canSaveChart).toBe(true);
    });

    it('unlocks the active dataset when a pending switch is cancelled', () => {
        const { view, switchDataset, settings, pending, speed } = setup();
        const original = settings.selectedDataset;
        switchDataset();
        settings.loadMeasurement(original);
        pending.next(speed);
        expect(settings.sourceConfig.datasetId).toBe('id-power');
        expect(view.canSaveChart).toBe(true);
    });

    it('refreshes the default gauge label when a switch remaps the field', async () => {
        const { view, switchDataset, pending, speed } = setup();
        const config = view.dataView.visualizationConfig;
        expect(config.displayName).toBe('power');
        switchDataset();
        pending.next(speed);
        await expect
            .poll(() => config.selectedProperty.runtimeName)
            .toBe('speed');
        expect(config.displayName).toBe('speed');
    });

    it('keeps a legacy gauge label when the field has no saved source index', () => {
        const { view, settings } = setup();
        const config = view.dataView.visualizationConfig;
        delete config.selectedProperty.sourceIndex;
        config.displayName = 'Power (kW)';
        settings.triggerDataRefresh();
        expect(config.selectedProperty.sourceIndex).toBe(0);
        expect(config.displayName).toBe('Power (kW)');
    });

    it('keeps a custom gauge label on a compatible field across datasets', async () => {
        const { fixture, settings, view, switchDataset, pending, speed } =
            setup();
        const panel: HTMLElement = fixture.nativeElement;
        panel.querySelectorAll<HTMLElement>('[role=tab]')[1].click();
        fixture.detectChanges();
        await fixture.whenStable();
        const label = () =>
            panel.querySelector<HTMLInputElement>(
                'sp-data-explorer-gauge-widget-config input[type=text]',
            );
        await expect.poll(() => label()?.value).toBe('power');
        label().value = 'Power (kW)';
        label().dispatchEvent(new Event('input'));
        fixture.detectChanges();
        switchDataset();
        pending.next({ ...speed, eventSchema: dataset('power').eventSchema });
        await expect.poll(() => view.canSaveChart).toBe(true);
        fixture.detectChanges();
        expect(
            settings.sourceConfig.queryConfig.resultLabelOverrides['power:0'],
        ).toBe('Power (kW)');
        expect(label().value).toBe('Power (kW)');
    });
});
