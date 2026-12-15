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

import { Component, inject, ChangeDetectionStrategy } from '@angular/core';
import { BaseWidgetConfig } from '../../base/base-widget-config';
import {
    TrafficLightVisConfig,
    TrafficLightWidgetModel,
} from '../model/traffic-light-widget.model';
import { DataExplorerField } from '@streampipes/platform-services';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { SpVisualizationConfigOuterComponent } from '../../../chart-config/visualization-config-outer/visualization-config-outer.component';
import { FormFieldComponent } from '@streampipes/shared-ui';
import { SelectSinglePropertyConfigComponent } from '../../../chart-config/select-single-property-config/select-single-property-config.component';
import { MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { FormsModule } from '@angular/forms';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { MatCheckbox } from '@angular/material/checkbox';

import { ChartSettingsSectionComponent } from '../../../chart-config/settings-section.component';

@Component({
    selector: 'sp-data-explorer-traffic-light-widget-config',
    templateUrl: './traffic-light-widget-config.component.html',
    styleUrls: ['./traffic-light-widget-config.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpVisualizationConfigOuterComponent,
        ChartSettingsSectionComponent,
        SelectSinglePropertyConfigComponent,
        FormFieldComponent,
        MatFormField,
        MatInput,
        FormsModule,
        MatRadioGroup,
        MatRadioButton,
        MatCheckbox,
        TranslatePipe,
    ],
})
export class TrafficLightWidgetConfigComponent extends BaseWidgetConfig<
    TrafficLightWidgetModel,
    TrafficLightVisConfig
> {
    translateService: TranslateService = inject(TranslateService);
    warningRangeInterval: string;

    selectWarningRange(selectedWarningRange: string): void {
        const formattedValue = selectedWarningRange?.replace(',', '.');
        const numericValue = parseFloat(formattedValue);
        if (!isNaN(numericValue)) {
            this.currentlyConfiguredWidget.visualizationConfig.selectedWarningRange =
                numericValue;
        } else {
            this.currentlyConfiguredWidget.visualizationConfig.selectedWarningRange =
                null;
        }
        this.updateWarningRangeInterval();
        this.triggerViewRefresh();
    }

    selectFieldToObserve(selectedFieldToObserve: DataExplorerField): void {
        this.currentlyConfiguredWidget.visualizationConfig.selectedFieldToObserve =
            selectedFieldToObserve;
        this.triggerViewRefresh();
    }

    selectUpperLimit(selectedUpperLimit: boolean): void {
        this.currentlyConfiguredWidget.visualizationConfig.selectedUpperLimit =
            selectedUpperLimit;
        this.updateWarningRangeInterval();
        this.triggerViewRefresh();
    }

    selectToShowValue(selectedToShowValue: boolean): void {
        this.currentlyConfiguredWidget.visualizationConfig.selectedToShowValue =
            selectedToShowValue;
        this.triggerViewRefresh();
    }

    selectThreshold(selectedThreshold: string): void {
        const formattedValue = selectedThreshold?.replace(',', '.');
        const numericValue = parseFloat(formattedValue);
        if (!isNaN(numericValue)) {
            this.currentlyConfiguredWidget.visualizationConfig.selectedThreshold =
                numericValue;
        } else {
            this.currentlyConfiguredWidget.visualizationConfig.selectedThreshold =
                null;
        }
        this.updateWarningRangeInterval();
        this.triggerViewRefresh();
    }

    protected applyWidgetConfig(config: TrafficLightVisConfig): void {
        config.selectedFieldToObserve = this.fieldService.getSelectedField(
            config.selectedFieldToObserve,
            this.fieldProvider.allFields,
            () => this.fieldProvider.allFields[0],
        );
        this.currentlyConfiguredWidget.visualizationConfig.selectedUpperLimit ??= true;
        this.updateWarningRangeInterval();
    }
    protected requiredFieldsForChartPresent(): boolean {
        return true;
    }

    restrictInput(event: KeyboardEvent): void {
        const inputValue = (event.target as HTMLInputElement).value;
        const allowedKeys = [
            '0',
            '1',
            '2',
            '3',
            '4',
            '5',
            '6',
            '7',
            '8',
            '9',
            'Tab',
            'Backspace',
            'ArrowLeft',
            'ArrowRight',
            'Delete',
        ];

        const pointOrComma = ['.', ','];
        if (pointOrComma.includes(event.key)) {
            if (inputValue.includes('.') || inputValue.includes(',')) {
                event.preventDefault();
                return;
            }
        }

        if (
            !allowedKeys.includes(event.key) &&
            !pointOrComma.includes(event.key) &&
            !(event.ctrlKey || event.metaKey)
        ) {
            event.preventDefault();
        }
    }

    updateWarningRangeInterval(): void {
        if (
            this.currentlyConfiguredWidget.visualizationConfig
                .selectedThreshold != null &&
            this.currentlyConfiguredWidget.visualizationConfig
                .selectedWarningRange != null
        ) {
            const rangeValue =
                this.currentlyConfiguredWidget.visualizationConfig
                    .selectedThreshold *
                (this.currentlyConfiguredWidget.visualizationConfig
                    .selectedWarningRange /
                    100);

            if (
                this.currentlyConfiguredWidget.visualizationConfig
                    .selectedWarningRange === 0
            ) {
                this.warningRangeInterval = this.translateService.instant(
                    'No Warning Range defined',
                );
            } else if (
                this.currentlyConfiguredWidget.visualizationConfig
                    .selectedUpperLimit
            ) {
                const lowerBound =
                    this.currentlyConfiguredWidget.visualizationConfig
                        .selectedThreshold - rangeValue;
                this.warningRangeInterval =
                    this.translateService.instant('Current Warning Range: ') +
                    `${lowerBound} ${this.translateService.instant('to')} ${this.currentlyConfiguredWidget.visualizationConfig.selectedThreshold}`;
            } else {
                const upperBound =
                    this.currentlyConfiguredWidget.visualizationConfig
                        .selectedThreshold + rangeValue;
                this.warningRangeInterval =
                    this.translateService.instant('Current Warning Range: ') +
                    `${this.currentlyConfiguredWidget.visualizationConfig.selectedThreshold} ${this.translateService.instant('to')} ${upperBound}`;
            }
        } else {
            this.warningRangeInterval = '';
        }
    }
}
