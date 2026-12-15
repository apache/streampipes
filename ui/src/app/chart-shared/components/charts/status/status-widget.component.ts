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
    OnInit,
    ChangeDetectionStrategy,
    inject,
} from '@angular/core';
import { BaseDataExplorerWidgetDirective } from '../base/base-data-explorer-widget.directive';
import { ChartTimeFormatService } from '../../../services/formatting';
import { StatusWidgetModel } from './model/status-widget.model';
import {
    DataExplorerField,
    SpQueryResult,
} from '@streampipes/platform-services';
import { NgClass, NgStyle } from '@angular/common';
import { NoDataInDateRangeComponent } from '../base/no-data/no-data-in-date-range.component';
import { TranslatePipe } from '@ngx-translate/core';

@Component({
    selector: 'sp-data-explorer-status-widget',
    host: { class: 'flex-row' },
    templateUrl: './status-widget.component.html',
    styleUrls: ['./status-widget.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [NgStyle, NoDataInDateRangeComponent, NgClass, TranslatePipe],
})
export class StatusWidgetComponent
    extends BaseDataExplorerWidgetDirective<StatusWidgetModel>
    implements OnInit
{
    width: number;
    height: number;

    row: any[][];
    header: string[];

    containerWidth: number;
    containerHeight: number;

    lightWidth: number;
    lightHeight: number;

    selectedDataType: string;
    selectedInterval: number;
    showLastSeen: boolean;
    selectedBooleanFieldToObserve?: DataExplorerField;
    selectedMappingGreenTrue: boolean;

    lastTimestamp = 0;
    active: boolean | undefined;

    private readonly timeFormatService = inject(ChartTimeFormatService);

    get lastSeenLabel(): string {
        return this.timeFormatService.formatTimestamp(this.lastTimestamp);
    }

    ngOnInit(): void {
        super.ngOnInit();
        this.updateSettings();
    }

    updateSettings(): void {
        this.selectedDataType =
            this.dataExplorerWidget.visualizationConfig.selectedDataType ??
            'number';
        this.selectedInterval =
            this.dataExplorerWidget.visualizationConfig.selectedInterval;
        this.showLastSeen =
            this.dataExplorerWidget.visualizationConfig.showLastSeen;
        this.selectedBooleanFieldToObserve =
            this.dataExplorerWidget.visualizationConfig.selectedBooleanFieldToObserve;
        this.selectedMappingGreenTrue =
            this.dataExplorerWidget.visualizationConfig.selectedMappingGreenTrue;
    }

    getNumericalStatus(): void {
        const timestamp = new Date().getTime();
        this.active =
            this.lastTimestamp >= timestamp - this.selectedInterval * 1000;
    }

    getBooleanStatus(): void {
        const field = this.selectedBooleanFieldToObserve;
        const index = field
            ? this.header.indexOf(field.fullDbName ?? field.runtimeName)
            : -1;
        const value: unknown = index >= 0 ? this.row[0][index] : undefined;
        // A saved chart can still point at a numeric aggregation of a Boolean field.
        const normalized =
            typeof value === 'string' ? value.trim().toLowerCase() : value;
        if (normalized === true || normalized === 'true') {
            this.active = this.selectedMappingGreenTrue;
        } else if (normalized === false || normalized === 'false') {
            this.active = !this.selectedMappingGreenTrue;
        } else {
            this.active = undefined;
        }
    }

    refreshView(): void {
        this.updateSettings();
        if (this.row !== undefined && this.row.length > 0) {
            if (this.selectedDataType == 'boolean') {
                this.getBooleanStatus();
            } else {
                this.getNumericalStatus();
            }
        }
    }

    beforeDataFetched(): void {
        this.setShownComponents(false, false, true, false);
    }

    onDataReceived(spQueryResult: SpQueryResult[]): void {
        const series = spQueryResult[0]?.allDataSeries?.[0];
        if (series?.rows?.length) {
            this.header = series.headers;
            this.row = series.rows;
            this.lastTimestamp = this.row[0][0];
            this.refreshView();
            this.setShownComponents(false, true, false, false);
        } else {
            this.row = [];
            this.active = false;
            this.setShownComponents(true, false, false, false);
        }
    }

    onResize(_width: number, _heigth: number): void {}

    handleUpdatedFields(): void {
        this.updateSettings();
    }
}
