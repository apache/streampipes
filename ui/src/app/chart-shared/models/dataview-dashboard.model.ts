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
    ClientDashboardItem,
    DataExplorerDataConfig,
    DataExplorerField,
    DataExplorerWidgetModel,
    SpLogMessage,
    SpQueryResult,
    TimeSettings,
} from '@streampipes/platform-services';
import { EChartsOption } from 'echarts';
import { WidgetSize } from './dataset.model';
import { EventEmitter } from '@angular/core';
import { FieldUpdateInfo } from './field-update.model';
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { Observable } from 'rxjs';

export interface BaseWidgetData<T extends DataExplorerWidgetModel> {
    removeWidgetCallback: EventEmitter<boolean>;
    timerCallback: EventEmitter<boolean>;
    errorCallback: EventEmitter<SpLogMessage>;
    dataReceivedCallback: EventEmitter<SpQueryResult[]>;

    editMode: boolean;
    kioskMode: boolean;
    observableGenerator: ObservableGenerator;
    initialSize: WidgetSize;
    timeSettings: TimeSettings;

    dataViewDashboardItem: ClientDashboardItem;
    dataExplorerWidget: T;
    dataViewMode: boolean;
    previewMode: boolean;
    gridMode: boolean;
    deferInitialDataLoad?: boolean;
    widgetIndex?: number;
    dashboardChartOverrides?: DashboardChartOverrides;

    cleanupSubscriptions(): void;
}

export interface DashboardChartOverrides {
    hideToolbox?: boolean;
    borderThickness?: number;
}

export interface ObservableGenerator {
    generateObservables(
        startTime: number,
        endTime: number,
        dataConfig: DataExplorerDataConfig,
        widgetId: string,
        maxRowCountPerTag: number,
    ): Observable<SpQueryResult>[];
}

export interface SpEchartsRenderer<T extends DataExplorerWidgetModel> {
    render(
        queryResult: SpQueryResult[],
        widgetConfig: T,
        widgetSize: WidgetSize,
    ): EChartsOption;

    handleUpdatedFields(
        fieldUpdateInfo: FieldUpdateInfo,
        widgetConfig: T,
    ): void;
}

export interface IWidget<T extends DataExplorerWidgetModel> {
    id: string;
    label: string;
    widgetComponent: any;
    widgetConfigurationComponent?: any;
    widgetAppearanceConfigurationComponent?: any;
    appearanceInputs?: { hideLegend: boolean };
    chartRenderer?: SpEchartsRenderer<T>;
    alias?: string;
    icon?: string;
    description?: string;
}

export interface WidgetChartAppearanceConfig {
    showLegend: boolean;
    showToolbox: boolean;
    showTooltip: boolean;
}

export interface WidgetNumberFormatConfig {
    /** Fixed fraction digits; unset means automatic formatting. */
    decimals?: number;
    /** Show stored values unchanged instead of formatting them. */
    rawValues?: boolean;
}

export interface WidgetNumberAppearanceConfig extends WidgetBaseAppearanceConfig {
    numberFormat?: WidgetNumberFormatConfig;
}

export interface DataZoomConfig {
    show: boolean;
    type: 'slider' | 'inside';
}

export interface TimeSeriesAppearanceConfig extends WidgetEchartsAppearanceConfig {
    dataZoom: DataZoomConfig;
}

export interface WidgetEchartsAppearanceConfig extends WidgetNumberAppearanceConfig {
    chartAppearance: WidgetChartAppearanceConfig;
}

export interface WidgetBaseAppearanceConfig {
    backgroundColor: string;
    textColor: string;
    widgetTitle: string;
}

export interface ChartTypeChangeMessage {
    widgetId: string;
    newWidgetTypeId: string;
    deferInitialDataLoad?: boolean;
}

export interface RefreshMessage {
    datasetChange?: 'switch' | 'restore';
    refreshData: boolean;
    refreshView: boolean;
}

export interface FieldProvider {
    primaryTimestampField?: DataExplorerField;
    allFields: DataExplorerField[];
    numericFields: DataExplorerField[];
    booleanFields: DataExplorerField[];
    dimensionFields: DataExplorerField[];
    nonNumericFields: DataExplorerField[];
}

export interface AxisConfig {
    autoScaleActive: boolean;
    axisMin: number;
    axisMax: number;
}

export interface DataExplorerVisConfig {
    forType?: number | string;
    configurationValid: boolean;
}

export interface SupportsUnsavedChangeDialog {
    confirmLeaveDialog(
        route: ActivatedRouteSnapshot,
        state: RouterStateSnapshot,
    ): Observable<boolean>;
}
