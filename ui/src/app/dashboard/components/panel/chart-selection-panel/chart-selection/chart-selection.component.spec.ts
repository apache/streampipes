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

import { CdkVirtualScrollViewport } from '@angular/cdk/scrolling';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideTranslateService } from '@ngx-translate/core';
import { ChartService } from '@streampipes/platform-services';
import { FeatureCardService } from '@streampipes/shared-ui';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ChartRegistry } from '../../../../../chart-shared/registry/chart-registry.service';
import { ChartRoutingService } from '../../../../../chart-shared/services/chart-routing.service';
import { AuthService } from '../../../../../services/auth.service';
import { ChartSelectionComponent } from './chart-selection.component';

describe('Dashboard chart selection', () => {
    it('renders only a window of chart summaries and keeps preview separate from add', async () => {
        const resources = Array.from({ length: 5000 }, (_, i) => ({
            elementId: String(i),
            name: 'Chart ' + i,
            datasetName: 'Telemetry',
            widgetType: 'table',
        }));
        const openFeatureCard = vi.fn();
        TestBed.configureTestingModule({
            imports: [ChartSelectionComponent],
            providers: [
                provideTranslateService(),
                { provide: AuthService, useValue: { hasRole: () => true } },
                { provide: ChartRoutingService, useValue: {} },
                {
                    provide: ChartRegistry,
                    useValue: {
                        getRegisteredChartSummary: (id: string) => ({
                            id,
                            label: 'Table',
                            icon: 'table_chart',
                        }),
                    },
                },
                {
                    provide: ChartService,
                    useValue: { getChartSummary: () => of({ resources }) },
                },
                { provide: FeatureCardService, useValue: { openFeatureCard } },
            ],
        });
        const fixture = TestBed.createComponent(ChartSelectionComponent);
        const picker = fixture.componentInstance;
        const add = vi.fn();
        picker.addChartEmitter.subscribe(add);
        fixture.detectChanges();
        const viewport = fixture.debugElement.query(
            By.directive(CdkVirtualScrollViewport),
        ).componentInstance as CdkVirtualScrollViewport;
        // JSDOM has no layout. Give the viewport room for five visible rows.
        vi.spyOn(viewport, 'measureViewportSize').mockReturnValue(
            picker.chartItemSize * 5,
        );
        viewport.checkViewportSize();
        await fixture.whenStable();
        fixture.detectChanges();

        const rows = (
            fixture.nativeElement as HTMLElement
        ).querySelectorAll<HTMLElement>('sp-chart-preview');
        expect(viewport.getDataLength()).toBe(resources.length);
        expect(rows.length).toBeGreaterThanOrEqual(5);
        expect(rows.length).toBeLessThanOrEqual(5 + 2 * 8);
        expect(
            rows[0].querySelector('sp-chart-type-preview svg .grid-lines'),
        ).not.toBeNull();
        expect(rows[0].style.height).toBe(picker.chartItemSize + 'px');

        rows[0]
            .querySelector<HTMLButtonElement>(
                '[data-cy="chart-preview-feature-card"]',
            )
            .click();
        expect(openFeatureCard).toHaveBeenCalledWith('chart', '0');
        expect(add).not.toHaveBeenCalled();
        rows[0]
            .querySelector<HTMLButtonElement>(
                '[data-cy="add-chart-btn-Chart0"]',
            )
            .click();
        expect(add).toHaveBeenCalledWith('0');
    });
});
