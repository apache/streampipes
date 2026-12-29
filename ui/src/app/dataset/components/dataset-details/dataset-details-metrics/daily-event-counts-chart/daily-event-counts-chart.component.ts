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

import {
    Component,
    inject,
    Input,
    ChangeDetectionStrategy,
} from '@angular/core';
import { MatIcon } from '@angular/material/icon';
import { EChartsOption } from 'echarts';
import { NgxEchartsDirective } from 'ngx-echarts';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { SpBasicInnerPanelComponent } from '@streampipes/shared-ui';

export interface DailyEventCount {
    label: string;
    count: number;
}

@Component({
    selector: 'sp-daily-event-counts-chart',
    templateUrl: './daily-event-counts-chart.component.html',
    styleUrls: ['./daily-event-counts-chart.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatIcon,
        SpBasicInnerPanelComponent,
        NgxEchartsDirective,
        TranslatePipe,
    ],
})
export class DailyEventCountsChartComponent {
    private readonly translate = inject(TranslateService);
    chartOptions?: EChartsOption;
    unavailable = false;

    @Input()
    set dailyEventCounts(counts: DailyEventCount[] | null) {
        this.unavailable = counts === null;
        this.chartOptions = counts?.some(day => day.count > 0)
            ? this.makeChartOptions(counts)
            : undefined;
    }

    private makeChartOptions(
        dailyEventCounts: DailyEventCount[],
    ): EChartsOption {
        const events = this.translate.instant('Events');
        return {
            color: ['#0f7f8f'],
            tooltip: {
                trigger: 'axis',
            },
            grid: {
                top: 24,
                right: 24,
                bottom: 32,
                left: 56,
            },
            xAxis: {
                type: 'category',
                data: dailyEventCounts.map(bucket => bucket.label),
                axisTick: {
                    alignWithLabel: true,
                },
            },
            yAxis: {
                type: 'value',
                name: events,
                minInterval: 1,
            },
            series: [
                {
                    name: events,
                    type: 'bar',
                    barMaxWidth: 100,
                    data: dailyEventCounts.map(bucket => bucket.count),
                    itemStyle: {
                        borderRadius: [4, 4, 0, 0],
                    },
                },
            ],
        };
    }
}
