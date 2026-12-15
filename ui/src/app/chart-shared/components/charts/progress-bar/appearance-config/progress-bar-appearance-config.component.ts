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
    OnInit,
    ChangeDetectionStrategy,
} from '@angular/core';
import { FormFieldComponent } from '@streampipes/shared-ui';
import { TranslatePipe } from '@ngx-translate/core';
import { SpNumberFormatConfigComponent } from '../../../chart-config/number-format-config/number-format-config.component';
import { ProgressBarAppearanceConfig } from '../model/progress-bar-widget.model';
import { ChartConfigurationService } from '../../../../services/chart-configuration.service';
import { ChartColorPickerComponent } from '../../../chart-config/chart-color-picker.component';
import { ChartSettingsSectionComponent } from '../../../chart-config/settings-section.component';

@Component({
    selector: 'sp-progress-bar-widget-appearance-config',
    templateUrl: './progress-bar-appearance-config.component.html',
    styleUrls: ['./progress-bar-appearance-config.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartSettingsSectionComponent,
        FormFieldComponent,
        TranslatePipe,
        SpNumberFormatConfigComponent,
        ChartColorPickerComponent,
    ],
})
export class ProgressBarWidgetAppearanceConfigComponent implements OnInit {
    private widgetConfigurationService = inject(ChartConfigurationService);

    @Input()
    appearanceConfig: ProgressBarAppearanceConfig;

    readonly presetColors = [
        '#2563EB',
        '#16A34A',
        '#F59E0B',
        '#DC2626',
        '#0F766E',
        '#9333EA',
    ];

    ngOnInit(): void {
        this.ensureAppearanceConfig();
    }

    get config(): ProgressBarAppearanceConfig {
        return this.ensureAppearanceConfig();
    }

    setColor(key: 'progressColor' | 'trackColor', color: string): void {
        this.config[key] = color;
        this.widgetConfigurationService.notify({
            refreshView: true,
            refreshData: false,
        });
    }

    private ensureAppearanceConfig(): ProgressBarAppearanceConfig {
        this.appearanceConfig ??= {
            backgroundColor: 'var(--color-bg-0)',
            textColor: 'var(--color-default-text)',
            widgetTitle: '',
            numberFormat: {},
        };

        this.appearanceConfig.progressColor ??= '#2563EB';
        this.appearanceConfig.trackColor ??= 'rgba(148, 163, 184, 0.24)';

        return this.appearanceConfig;
    }
}
