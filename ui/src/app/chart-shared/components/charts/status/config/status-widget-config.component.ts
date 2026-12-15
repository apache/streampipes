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

import { Component, ChangeDetectionStrategy } from '@angular/core';
import { BaseWidgetConfig } from '../../base/base-widget-config';
import {
    StatusVisConfig,
    StatusWidgetModel,
} from '../model/status-widget.model';
import { DataExplorerField } from '@streampipes/platform-services';
import { SpVisualizationConfigOuterComponent } from '../../../chart-config/visualization-config-outer/visualization-config-outer.component';
import { FormFieldComponent } from '@streampipes/shared-ui';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { FormsModule } from '@angular/forms';
import { MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatCheckbox } from '@angular/material/checkbox';
import { SelectSinglePropertyConfigComponent } from '../../../chart-config/select-single-property-config/select-single-property-config.component';
import { TranslatePipe } from '@ngx-translate/core';

import { ChartSettingsSectionComponent } from '../../../chart-config/settings-section.component';

@Component({
    selector: 'sp-data-explorer-status-widget-config',
    templateUrl: './status-widget-config.component.html',
    styleUrls: ['./status-widget-config.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpVisualizationConfigOuterComponent,
        ChartSettingsSectionComponent,
        FormFieldComponent,
        MatRadioGroup,
        FormsModule,
        MatRadioButton,
        MatFormField,
        MatInput,
        MatCheckbox,
        SelectSinglePropertyConfigComponent,
        TranslatePipe,
    ],
})
export class StatusWidgetConfigComponent extends BaseWidgetConfig<
    StatusWidgetModel,
    StatusVisConfig
> {
    selectDataType(selectedDataType: string): void {
        this.currentlyConfiguredWidget.visualizationConfig.selectedDataType =
            selectedDataType;
        this.triggerViewRefresh();
    }

    selectInterval(selectedInterval: number): void {
        if (!Number.isFinite(selectedInterval) || selectedInterval < 0) return;
        this.currentlyConfiguredWidget.visualizationConfig.selectedInterval =
            selectedInterval;
        this.triggerViewRefresh();
    }

    showLastSeen(selectedLastSeen: boolean): void {
        this.currentlyConfiguredWidget.visualizationConfig.showLastSeen =
            selectedLastSeen;
        this.triggerViewRefresh();
    }

    selectBooleanFieldToObserve(
        selectedBooleanFieldToObserve: DataExplorerField,
    ): void {
        this.currentlyConfiguredWidget.visualizationConfig.selectedBooleanFieldToObserve =
            selectedBooleanFieldToObserve;
        this.triggerViewRefresh();
    }

    selectMappingGreenTrue(selectedMappingGreenTrue: boolean): void {
        this.currentlyConfiguredWidget.visualizationConfig.selectedMappingGreenTrue =
            selectedMappingGreenTrue;
        this.triggerViewRefresh();
    }

    protected applyWidgetConfig(config: StatusVisConfig): void {
        config.selectedDataType ??= 'number';
        config.selectedBooleanFieldToObserve =
            this.fieldService.getSelectedField(
                config.selectedBooleanFieldToObserve,
                this.fieldProvider.booleanFields,
                () => this.fieldProvider.booleanFields[0],
            );
        config.selectedInterval ??= 5;
        config.selectedMappingGreenTrue ??= true;
    }
    protected requiredFieldsForChartPresent(): boolean {
        return true;
    }
}
