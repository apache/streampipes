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
import { DataExplorerWidgetModel } from '@streampipes/platform-services';
import { ChartDataSettingsComponent } from './data-settings/chart-data-settings.component';
import { MatIcon } from '@angular/material/icon';
import { MatTab, MatTabGroup, MatTabLabel } from '@angular/material/tabs';
import { ChartVisualisationSettingsComponent } from './visualisation-settings/chart-visualisation-settings.component';
import { ChartAppearanceSettingsComponent } from './appearance-settings/chart-appearance-settings.component';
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
        TranslatePipe,
    ],
})
export class ChartDesignerPanelComponent {
    @Input() currentlyConfiguredWidget: DataExplorerWidgetModel;
    @Output() datasetChanged = new EventEmitter<void>();
    @Output() defaultWidgetCreated = new EventEmitter<void>();

    @ViewChild(ChartDataSettingsComponent)
    dataSettingsPanel: ChartDataSettingsComponent;

    selectedIndex = 0;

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
}
