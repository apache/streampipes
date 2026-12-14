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
    Input,
    OnChanges,
    OnInit,
    SimpleChanges,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import { DataExplorerWidgetModel } from '@streampipes/platform-services';
import { ChartTypeService } from '../../../../../chart-shared/services/chart-type.service';
import { IWidget } from '../../../../../chart-shared/models/dataview-dashboard.model';
import { ChartRegistry } from '../../../../../chart-shared/registry/chart-registry.service';
import { ChartTypePickerComponent } from './chart-type-picker.component';
import { NgComponentOutlet } from '@angular/common';
import { ChartAppearanceSettingsComponent } from '../appearance-settings/chart-appearance-settings.component';

@Component({
    selector: 'sp-chart-visualisation-settings',
    host: { class: 'flex-row' },
    templateUrl: './chart-visualisation-settings.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartAppearanceSettingsComponent,
        ChartTypePickerComponent,
        NgComponentOutlet,
    ],
})
export class ChartVisualisationSettingsComponent implements OnInit, OnChanges {
    private widgetTypeService = inject(ChartTypeService);
    private widgetRegistryService = inject(ChartRegistry);

    @Input() currentlyConfiguredWidget: DataExplorerWidgetModel;

    availableWidgets: IWidget<any>[];
    activeWidgetType: IWidget<any>;

    ngOnInit(): void {
        this.availableWidgets =
            this.widgetRegistryService.getAvailableChartTemplates();
        this.selectWidget();
    }

    ngOnChanges(changes: SimpleChanges) {
        if (changes.currentlyConfiguredWidget) {
            this.selectWidget();
        }
    }

    selectWidget(): void {
        this.activeWidgetType = this.widgetRegistryService.getChartTemplate(
            this.currentlyConfiguredWidget.widgetType,
        );
    }

    triggerWidgetTypeChange(id: string): void {
        this.currentlyConfiguredWidget.widgetType = id;
        this.widgetTypeService.notify({
            widgetId: this.currentlyConfiguredWidget.elementId,
            newWidgetTypeId: id,
        });
        this.selectWidget();
    }
}
