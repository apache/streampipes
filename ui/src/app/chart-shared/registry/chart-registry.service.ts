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

import { IWidget } from '../models/dataview-dashboard.model';
import { Injectable, inject } from '@angular/core';
import { TableWidgetConfigComponent } from '../components/charts/table/config/table-widget-config.component';
import { TableWidgetComponent } from '../components/charts/table/table-widget.component';
import { TableWidgetAppearanceConfigComponent } from '../components/charts/table/appearance-config/table-widget-appearance-config.component';
import { MapWidgetConfigComponent } from '../components/charts/map/config/map-widget-config.component';
import { MapWidgetComponent } from '../components/charts/map/map-widget.component';
import { HeatmapWidgetConfigComponent } from '../components/charts/heatmap/config/heatmap-widget-config.component';
import { StatusHeatmapWidgetConfigComponent } from '../components/charts/status-heatmap/config/status-heatmap-widget-config.component';
import { TimeSeriesChartWidgetConfigComponent } from '../components/charts/time-series-chart/config/time-series-chart-widget-config.component';
import { ImageWidgetConfigComponent } from '../components/charts/image/config/image-widget-config.component';
import { ImageWidgetComponent } from '../components/charts/image/image-widget.component';
import { IndicatorWidgetConfigComponent } from '../components/charts/indicator/config/indicator-chart-widget-config.component';
import { IndicatorAppearanceConfigComponent } from '../components/charts/indicator/appearance-config/indicator-appearance-config.component';
import { CorrelationWidgetConfigComponent } from '../components/charts/correlation-chart/config/correlation-chart-widget-config.component';
import { SpEchartsWidgetComponent } from '../components/charts/base/echarts-widget.component';
import { HeatmapWidgetModel } from '../components/charts/heatmap/model/heatmap-widget.model';
import { StatusHeatmapWidgetModel } from '../components/charts/status-heatmap/model/status-heatmap-widget.model';
import { SpValueHeatmapWidgetConfigComponent } from '../components/charts/value-heatmap/config/value-heatmap-chart-widget-config.component';
import { SpHistogramChartWidgetConfigComponent } from '../components/charts/histogram/config/histogram-chart-widget-config.component';
import { SpPieChartWidgetConfigComponent } from '../components/charts/pie/config/pie-chart-widget-config.component';
import { HistogramChartWidgetModel } from '../components/charts/histogram/model/histogram-chart-widget.model';
import { PieChartWidgetModel } from '../components/charts/pie/model/pie-chart-widget.model';
import { ValueHeatmapChartWidgetModel } from '../components/charts/value-heatmap/model/value-heatmap-chart-widget.model';
import { SpHistogramRendererService } from '../components/charts/histogram/histogram-renderer.service';
import { SpHeatmapRendererService } from '../components/charts/heatmap/heatmap-renderer.service';
import { SpStatusHeatmapRendererService } from '../components/charts/status-heatmap/status-heatmap-renderer.service';
import { SpPieRendererService } from '../components/charts/pie/pie-renderer.service';
import { SpValueHeatmapRendererService } from '../components/charts/value-heatmap/value-heatmap-renderer.service';
import { CorrelationChartWidgetModel } from '../components/charts/correlation-chart/model/correlation-chart-widget.model';
import { SpScatterRendererService } from '../components/charts/scatter/scatter-renderer.service';
import { SpDensityRendererService } from '../components/charts/density/density-renderer.service';
import { TimeSeriesChartWidgetModel } from '../components/charts/time-series-chart/model/time-series-chart-widget.model';
import { SpTimeseriesRendererService } from '../components/charts/time-series-chart/sp-timeseries-renderer.service';
import { SpEchartsWidgetAppearanceConfigComponent } from '../components/chart-config/echarts-widget-appearance-config/echarts-widget-appearance-config.component';
import { SpTimeSeriesAppearanceConfigComponent } from '../components/charts/time-series-chart/appearance-config/time-series-appearance-config.component';
import { SpGaugeRendererService } from '../components/charts/gauge/gauge-renderer.service';
import { GaugeWidgetConfigComponent } from '../components/charts/gauge/config/gauge-widget-config.component';
import { GaugeWidgetModel } from '../components/charts/gauge/model/gauge-widget.model';
import { TrafficLightWidgetConfigComponent } from '../components/charts/traffic-light/config/traffic-light-widget-config.component';
import { TrafficLightWidgetComponent } from '../components/charts/traffic-light/traffic-light-widget.component';
import { StatusWidgetConfigComponent } from '../components/charts/status/config/status-widget-config.component';
import { StatusWidgetComponent } from '../components/charts/status/status-widget.component';
import { IndicatorWidgetComponent } from '../components/charts/indicator/indicator-widget.component';
import { TranslateService } from '@ngx-translate/core';
import { ValueCardWidgetComponent } from '../components/charts/value-card/value-card-widget.component';
import { ValueCardWidgetConfigComponent } from '../components/charts/value-card/config/value-card-widget-config.component';
import { ValueCardWidgetAppearanceConfigComponent } from '../components/charts/value-card/appearance-config/value-card-appearance-config.component';
import { ProgressBarWidgetComponent } from '../components/charts/progress-bar/progress-bar-widget.component';
import { ProgressBarWidgetConfigComponent } from '../components/charts/progress-bar/config/progress-bar-widget-config.component';
import { ProgressBarWidgetAppearanceConfigComponent } from '../components/charts/progress-bar/appearance-config/progress-bar-appearance-config.component';

export interface ChartTypeSummary {
    id: string;
    label: string;
    icon?: string;
}

@Injectable({ providedIn: 'root' })
export class ChartRegistry {
    private gaugeRenderer = inject(SpGaugeRendererService);
    private heatmapRenderer = inject(SpHeatmapRendererService);
    private statusHeatmapRenderer = inject(SpStatusHeatmapRendererService);
    private histogramRenderer = inject(SpHistogramRendererService);
    private pieRenderer = inject(SpPieRendererService);
    private valueHeatmapRenderer = inject(SpValueHeatmapRendererService);
    private scatterRenderer = inject(SpScatterRendererService);
    private densityRenderer = inject(SpDensityRendererService);
    private timeseriesRenderer = inject(SpTimeseriesRendererService);
    private translateService = inject(TranslateService);

    chartTypes: IWidget<any>[] = [];
    private registeredChartSummary = new Map<string, ChartTypeSummary>();

    constructor() {
        this.chartTypes = [
            {
                id: 'gauge',
                label: this.translateService.instant('Gauge'),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                appearanceInputs: { hideLegend: true },
                widgetConfigurationComponent: GaugeWidgetConfigComponent,
                widgetComponent: SpEchartsWidgetComponent<GaugeWidgetModel>,
                chartRenderer: this.gaugeRenderer,
                icon: 'speed',
                description: this.translateService.instant(
                    'The current value displayed in a gauge',
                ),
            },
            {
                id: 'table',
                label: this.translateService.instant('Table'),
                widgetAppearanceConfigurationComponent:
                    TableWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: TableWidgetConfigComponent,
                widgetComponent: TableWidgetComponent,
                icon: 'table_chart',
                description: this.translateService.instant(
                    'A table displaying the data in rows and columns',
                ),
            },
            {
                id: 'traffic-Light',
                label: this.translateService.instant('Traffic Light'),
                widgetConfigurationComponent: TrafficLightWidgetConfigComponent,
                widgetComponent: TrafficLightWidgetComponent,
                icon: 'traffic',
                description: this.translateService.instant(
                    'A traffic light that shows if a value is above/below a threshold',
                ),
            },
            {
                id: 'status',
                label: this.translateService.instant('Status'),
                widgetConfigurationComponent: StatusWidgetConfigComponent,
                widgetComponent: StatusWidgetComponent,
                icon: 'check_circle',
                description: this.translateService.instant(
                    'A simple red/green status light',
                ),
            },
            {
                id: 'map',
                label: this.translateService.instant('Map'),
                widgetConfigurationComponent: MapWidgetConfigComponent,
                widgetComponent: MapWidgetComponent,
                icon: 'map',
                description: this.translateService.instant(
                    'A map visualization for spatial coordinates',
                ),
            },
            {
                id: 'heatmap',
                label: this.translateService.instant('Time-Series Heatmap'),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: HeatmapWidgetConfigComponent,
                widgetComponent: SpEchartsWidgetComponent<HeatmapWidgetModel>,
                chartRenderer: this.heatmapRenderer,
                icon: 'view_column',
                description: this.translateService.instant(
                    'A heatmap that shows values mapped to a color range',
                ),
            },
            {
                id: 'status-heatmap',
                label: 'Status Heatmap',
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent:
                    StatusHeatmapWidgetConfigComponent,
                widgetComponent:
                    SpEchartsWidgetComponent<StatusHeatmapWidgetModel>,
                chartRenderer: this.statusHeatmapRenderer,
                icon: 'view_column',
                description: this.translateService.instant(
                    'A heatmap that lets you map specific values to a color',
                ),
            },
            {
                id: 'time-series-chart',
                label: this.translateService.instant('Time Series Chart'),
                widgetAppearanceConfigurationComponent:
                    SpTimeSeriesAppearanceConfigComponent,
                widgetConfigurationComponent:
                    TimeSeriesChartWidgetConfigComponent,
                widgetComponent:
                    SpEchartsWidgetComponent<TimeSeriesChartWidgetModel>,
                chartRenderer: this.timeseriesRenderer,
                icon: 'insert_chart',
                description: this.translateService.instant(
                    'A simple chart that shows values on a value/time graph',
                ),
            },
            {
                id: 'image',
                label: this.translateService.instant('Image'),
                widgetConfigurationComponent: ImageWidgetConfigComponent,
                widgetComponent: ImageWidgetComponent,
                icon: 'image',
                description: this.translateService.instant('Display an image'),
            },
            {
                id: 'value-card',
                label: this.translateService.instant('Value Card'),
                widgetAppearanceConfigurationComponent:
                    ValueCardWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: ValueCardWidgetConfigComponent,
                widgetComponent: ValueCardWidgetComponent,
                icon: 'view_agenda',
                description: this.translateService.instant(
                    'Display the latest values of multiple selected fields in a single card',
                ),
            },
            {
                id: 'progress-bar',
                label: this.translateService.instant('Progress Bar'),
                widgetAppearanceConfigurationComponent:
                    ProgressBarWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: ProgressBarWidgetConfigComponent,
                widgetComponent: ProgressBarWidgetComponent,
                icon: 'linear_scale',
                description: this.translateService.instant(
                    'Display the progress of a numeric value against a target',
                ),
            },
            {
                id: 'indicator-chart',
                label: this.translateService.instant('Indicator'),
                widgetAppearanceConfigurationComponent:
                    IndicatorAppearanceConfigComponent,
                widgetConfigurationComponent: IndicatorWidgetConfigComponent,
                widgetComponent: IndicatorWidgetComponent,
                icon: '123',
                description: this.translateService.instant(
                    'The current value displayed as a number',
                ),
            },
            {
                id: 'scatter-chart',
                label: this.translateService.instant('Scatter'),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: CorrelationWidgetConfigComponent,
                widgetComponent:
                    SpEchartsWidgetComponent<CorrelationChartWidgetModel>,
                chartRenderer: this.scatterRenderer,
                alias: 'correlation-chart',
                icon: 'grain',
                description: this.translateService.instant(
                    'Display points on an x/y plane',
                ),
            },
            {
                id: 'histogram-chart',
                label: this.translateService.instant('Histogram'),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent:
                    SpHistogramChartWidgetConfigComponent,
                widgetComponent:
                    SpEchartsWidgetComponent<HistogramChartWidgetModel>,
                chartRenderer: this.histogramRenderer,
                alias: 'distribution-chart',
                icon: 'bar_chart',
                description: this.translateService.instant(
                    'Shows the distribution of numerical data',
                ),
            },
            {
                id: 'pie-chart',
                label: this.translateService.instant('Pie'),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: SpPieChartWidgetConfigComponent,
                widgetComponent: SpEchartsWidgetComponent<PieChartWidgetModel>,
                chartRenderer: this.pieRenderer,
                icon: 'pie_chart',
                description: this.translateService.instant(
                    'A pie chart that shows the frequency of specific values',
                ),
            },
            {
                id: 'value-heatmap-chart',
                label: this.translateService.instant(
                    'Value Distribution Heatmap',
                ),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent:
                    SpValueHeatmapWidgetConfigComponent,
                widgetComponent:
                    SpEchartsWidgetComponent<ValueHeatmapChartWidgetModel>,
                chartRenderer: this.valueHeatmapRenderer,
                icon: 'grid_on',
                description: this.translateService.instant(
                    'A chart that shows the distribution of numerical data as a heatmap',
                ),
            },
            {
                id: 'density-chart',
                label: this.translateService.instant('2D Density Contour'),
                widgetAppearanceConfigurationComponent:
                    SpEchartsWidgetAppearanceConfigComponent,
                widgetConfigurationComponent: CorrelationWidgetConfigComponent,
                widgetComponent:
                    SpEchartsWidgetComponent<CorrelationChartWidgetModel>,
                chartRenderer: this.densityRenderer,
                icon: 'blur_on',
                description: this.translateService.instant(
                    'A chart that shows data points as dots on an x/y plane and highlights similar points',
                ),
            },
        ];
        this.makeChartSummary();
    }

    private makeChartSummary() {
        this.registeredChartSummary.clear();
        for (const { id, label, icon, alias } of this.chartTypes) {
            const summary = { id, label, icon };
            this.registeredChartSummary.set(id, summary);
            if (alias) {
                this.registeredChartSummary.set(alias, summary);
            }
        }
    }

    registerChart(chart: IWidget<any>): void {
        this.chartTypes.push(chart);
        this.makeChartSummary();
    }

    getAvailableChartTemplates(): IWidget<any>[] {
        return this.chartTypes.sort((a, b) => a.label.localeCompare(b.label));
    }

    getChartTemplate(chartId: string) {
        const widget = this.chartTypes.find(widget => widget.id === chartId);
        return widget !== undefined
            ? widget
            : this.findBackwardsCompatibleChart(chartId);
    }

    getChartType(chartId: string) {
        // for backwards compatibility in v0.95.0, we return either the ID or the new ID based on the alias
        return this.getChartTemplate(chartId).id;
    }

    getRegisteredChartSummary(chartId: string): ChartTypeSummary {
        return (
            this.registeredChartSummary.get(chartId) ?? {
                id: chartId,
                label: chartId,
            }
        );
    }

    private findBackwardsCompatibleChart(chartId: string): IWidget<any> {
        return this.chartTypes.find(
            chart => chart.alias !== undefined && chart.alias === chartId,
        );
    }
}
