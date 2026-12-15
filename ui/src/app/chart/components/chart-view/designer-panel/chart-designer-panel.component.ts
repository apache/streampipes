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
    EventEmitter,
    Input,
    Output,
    ViewChild,
    ChangeDetectionStrategy,
    forwardRef,
} from '@angular/core';
import {
    DataExplorerWidgetModel,
    DataExplorerDataConfig,
    DatasetMetadata,
} from '@streampipes/platform-services';
import { Tuple2 } from '../../../../core-model/base/Tuple2';
import { ChartDataSettingsComponent } from './data-settings/chart-data-settings.component';
import { MatIcon } from '@angular/material/icon';
import { MatTab, MatTabGroup, MatTabLabel } from '@angular/material/tabs';
import { ChartVisualisationSettingsComponent } from './visualisation-settings/chart-visualisation-settings.component';
import { ChartAppearanceSettingsComponent } from './appearance-settings/chart-appearance-settings.component';
import { MatButton } from '@angular/material/button';
import { TranslatePipe } from '@ngx-translate/core';

import { CHART_FIELD_NAVIGATION } from '../../../../chart-shared/components/chart-config/visualization-config-outer/visualization-config-outer.component';

@Component({
    providers: [
        {
            provide: CHART_FIELD_NAVIGATION,
            useExisting: forwardRef(() => ChartDesignerPanelComponent),
        },
    ],
    selector: 'sp-chart-designer-panel',
    host: { class: 'flex-row' },
    templateUrl: './chart-designer-panel.component.html',
    styleUrls: ['./chart-designer-panel.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatTabGroup,
        MatTab,
        MatTabLabel,
        MatIcon,
        ChartDataSettingsComponent,
        ChartVisualisationSettingsComponent,
        ChartAppearanceSettingsComponent,
        MatButton,
        TranslatePipe,
    ],
})
export class ChartDesignerPanelComponent {
    @Input() currentlyConfiguredWidget: DataExplorerWidgetModel;
    @Input() dataLakeMeasure: DatasetMetadata;
    @Input() newWidgetMode = false;
    @Output() datasetChanged = new EventEmitter<void>();

    @Output() addWidgetEmitter: EventEmitter<
        Tuple2<DatasetMetadata, DataExplorerWidgetModel>
    > = new EventEmitter<Tuple2<DatasetMetadata, DataExplorerWidgetModel>>();

    @Output() closeDesignerPanelEmitter = new EventEmitter();

    selectedIndex = 0;

    dataSettingsPanel: ChartDataSettingsComponent;

    get datasetChangePending(): boolean {
        return this.dataSettingsPanel?.datasetChangePending ?? false;
    }

    private fieldsRequested = false;

    chooseFields(): void {
        this.fieldsRequested = true;
        this.selectedIndex = 0;
    }

    focusRequestedFields(): void {
        if (this.fieldsRequested && this.selectedIndex === 0) {
            this.fieldsRequested = false;
            this.dataSettingsPanel?.focusFields();
        }
    }

    selectOptionsPanel(index: number) {
        this.selectedIndex = index;
    }

    createNewWidget() {
        this.newWidgetMode = false;

        // Set default name to the measure name
        if (
            this.currentlyConfiguredWidget.dataConfig.sourceConfigs.length > 0
        ) {
            this.currentlyConfiguredWidget.baseAppearanceConfig.widgetTitle =
                this.currentlyConfiguredWidget.dataConfig.sourceConfigs[0]
                    .measureName +
                ' - ' +
                this.currentlyConfiguredWidget.widgetType;
        }

        this.addWidgetEmitter.emit({
            a: this.dataLakeMeasure,
            b: this.currentlyConfiguredWidget,
        });
    }

    @ViewChild('dataSettingsPanel')
    public set content(dataSettingsPanel: ChartDataSettingsComponent) {
        this.dataSettingsPanel = dataSettingsPanel;
    }
    get dataConfig(): DataExplorerDataConfig {
        return this.currentlyConfiguredWidget
            .dataConfig as DataExplorerDataConfig;
    }
}
