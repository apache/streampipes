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
import { provideTranslateService } from '@ngx-translate/core';
import { describe, expect, it } from 'vitest';
import { DailyEventCountsChartComponent } from './daily-event-counts-chart.component';

describe('DailyEventCountsChartComponent', () => {
    it('distinguishes an empty week from a failed request and clears stale bars', () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService()],
        });
        const fixture = TestBed.createComponent(DailyEventCountsChartComponent);
        const chart = fixture.componentInstance;
        fixture.componentRef.setInput('dailyEventCounts', [
            { label: 'Mon', count: 0 },
            { label: 'Tue', count: 12 },
        ]);
        expect(chart.chartOptions?.series).toMatchObject([{ data: [0, 12] }]);

        fixture.componentRef.setInput('dailyEventCounts', [
            { label: 'Mon', count: 0 },
        ]);
        fixture.detectChanges();
        const status = () =>
            fixture.nativeElement.querySelector('[role="status"]').textContent;
        expect(chart.chartOptions).toBeUndefined();
        expect(status()).toContain('Found no data in selected time range');

        fixture.componentRef.setInput('dailyEventCounts', null);
        fixture.detectChanges();
        expect(status()).toContain('not available');
    });
});
