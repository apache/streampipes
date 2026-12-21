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
import { ActivatedRoute, provideRouter } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import {
    DatalakeRestService,
    DatasetMetadata,
    FilterExpressionGroup,
} from '@streampipes/platform-services';
import { SpAssetBrowserService } from '@streampipes/shared-ui';
import { of, Subject } from 'rxjs';
import { vi } from 'vitest';
import { ChartDataSettingsComponent } from './chart-data-settings.component';
import { chartDataset, selectedDimension } from './chart-dataset.fixture';

export function setupDataSettings({
    initialFields = 'selected',
    filters = false,
    second = chartDataset('B', ['machine']),
    newChart = false,
    pendingList = false,
    queryParams = {},
    withoutMeasure = false,
    legacy = false,
}: {
    initialFields?: 'selected' | 'automatic' | 'missing';
    second?: DatasetMetadata;
    filters?: boolean;
    newChart?: boolean;
    pendingList?: boolean;
    queryParams?: Record<string, string>;
    withoutMeasure?: boolean;
    legacy?: boolean;
} = {}) {
    const first = chartDataset('A', ['assetId', 'causeCategoryLevel1']);
    const summary = new Subject<{ resources: DatasetMetadata[] }>();
    const getMeasurementSummary = vi.fn(() =>
        of({ resources: [first, second] }),
    );
    if (pendingList) getMeasurementSummary.mockReturnValueOnce(summary);
    const load = vi.fn((id: string) =>
        of(id === first.elementId ? first : second),
    );
    const restore = vi.fn((_identifier: string) => of(first));
    const tags = vi.fn((name: string, _fields: string[]) =>
        of(new Map([['assetId', [name]]])),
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
    const expression: FilterExpressionGroup = {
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
            fields:
                initialFields === 'missing'
                    ? undefined
                    : initialFields === 'automatic'
                      ? []
                      : first.eventSchema.eventProperties.map(f =>
                            selectedDimension(f.runtimeName),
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
    fixture.componentRef.setInput('currentlyConfiguredWidget', widget);
    fixture.detectChanges();
    const panel: HTMLElement = fixture.nativeElement;
    const overlay = TestBed.inject(OverlayContainer).getContainerElement();
    const picker = panel.querySelector<HTMLButtonElement>(
        '[data-cy=data-explorer-select-data-set]',
    );
    const open = () => click('data-explorer-select-data-set');
    const select = (value: Pick<typeof first, 'elementId'>) => {
        const dataset = fixture.componentInstance
            .availableDatasets()
            .find(d => d.elementId === value.elementId);
        if (!dataset) {
            throw new Error('Unknown test dataset ' + value.elementId);
        }
        fixture.componentInstance.loadMeasurement(dataset);
        fixture.detectChanges();
        TestBed.tick();
    };
    const click = (id: string, root: HTMLElement = panel) => {
        const button = root.querySelector<HTMLButtonElement>(
            `[data-cy="${id}"]`,
        );
        if (!button) throw new Error('Missing button: ' + id);
        button.click();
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
