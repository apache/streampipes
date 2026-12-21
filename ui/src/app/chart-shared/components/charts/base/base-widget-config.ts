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

import { Directive, Input, OnDestroy, OnInit, inject } from '@angular/core';
import {
    DataExplorerWidgetModel,
    SourceConfig,
} from '@streampipes/platform-services';
import { ChartConfigurationService } from '../../../services/chart-configuration.service';
import {
    DataExplorerVisConfig,
    FieldProvider,
} from '../../../models/dataview-dashboard.model';
import { ChartFieldProviderService } from '../../../services/chart-field-provider.service';
import { chartFieldLabel } from '../../chart-config/chart-field-label.component';
import { Subscription } from 'rxjs';

@Directive()
export abstract class BaseWidgetConfig<
    T extends DataExplorerWidgetModel,
    V extends DataExplorerVisConfig,
>
    implements OnInit, OnDestroy
{
    protected widgetConfigurationService = inject(ChartConfigurationService);
    protected fieldService = inject(ChartFieldProviderService);

    @Input() currentlyConfiguredWidget: T;

    fieldProvider: FieldProvider;

    configChangedSubject: Subscription;

    ngOnInit(): void {
        this.makeFields();
        this.checkAndInitialize();
        this.configChangedSubject =
            this.widgetConfigurationService.configurationChangedSubject.subscribe(
                res => {
                    if (res.refreshData) {
                        this.makeFields();
                        this.checkAndInitialize();
                    }
                },
            );
    }

    checkAndInitialize() {
        if (!this.currentlyConfiguredWidget.visualizationConfig) {
            this.currentlyConfiguredWidget.visualizationConfig = {};
        }
        if (this.checkConfigurationValid()) {
            this.applyWidgetConfig(
                this.currentlyConfiguredWidget.visualizationConfig as V,
            );
        }
    }

    checkConfigurationValid() {
        this.currentlyConfiguredWidget.visualizationConfig.configurationValid =
            this.requiredFieldsForChartPresent();
        return this.currentlyConfiguredWidget.visualizationConfig
            .configurationValid;
    }

    protected readonly fieldLabel = chartFieldLabel;

    makeFields() {
        const sourceConfigs: SourceConfig[] =
            this.currentlyConfiguredWidget.dataConfig.sourceConfigs;
        this.fieldProvider =
            this.fieldService.generateFieldLists(sourceConfigs);
    }

    triggerDataRefresh() {
        this.widgetConfigurationService.notify({
            refreshData: true,
            refreshView: true,
        });
    }

    triggerViewRefresh() {
        this.widgetConfigurationService.notify({
            refreshData: false,
            refreshView: true,
        });
    }

    protected abstract applyWidgetConfig(config: V): void;

    protected abstract requiredFieldsForChartPresent(): boolean;

    ngOnDestroy(): void {
        this.configChangedSubject?.unsubscribe();
    }
}
