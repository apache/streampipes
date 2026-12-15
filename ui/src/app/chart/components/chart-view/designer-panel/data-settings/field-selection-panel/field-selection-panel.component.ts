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
    OnInit,
    Output,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    EventPropertyUnion,
    FieldConfig,
    SourceConfig,
} from '@streampipes/platform-services';
import { ChartFieldProviderService } from '../../../../../../chart-shared/services/chart-field-provider.service';
import { ChartConfigurationService } from '../../../../../../chart-shared/services/chart-configuration.service';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { FieldSelectionComponent } from '../field-selection/field-selection.component';
import { TranslatePipe } from '@ngx-translate/core';
import { FormsModule } from '@angular/forms';
import {
    MatFormField,
    MatPrefix,
    MatSuffix,
} from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { FieldSelectionActionsComponent } from '../../../../../../chart-shared/components/chart-config/field-selection-actions.component';
import { ChartSettingsSectionComponent } from '../../../../../../chart-shared/components/chart-config/settings-section.component';

@Component({
    selector: 'sp-field-selection-panel',
    templateUrl: './field-selection-panel.component.html',
    styleUrls: ['./field-selection-panel.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartSettingsSectionComponent,
        FieldSelectionActionsComponent,
        MatIconButton,
        MatIcon,
        FieldSelectionComponent,
        TranslatePipe,
        FormsModule,
        MatFormField,
        MatPrefix,
        MatSuffix,
        MatInput,
    ],
})
export class FieldSelectionPanelComponent implements OnInit {
    private fieldProvider = inject(ChartFieldProviderService);
    private widgetConfigService = inject(ChartConfigurationService);

    MAX_INITIAL_FIELDS = 3;

    @Input() sourceConfig: SourceConfig;
    @Input() selectInitialDefaults = true;

    @Output()
    initialFieldSelectionEvent: EventEmitter<void> = new EventEmitter();

    @Output() fieldsEdited = new EventEmitter<void>();

    automaticFields = false;
    fieldSearch = '';

    get filteredFields(): FieldConfig[] {
        const search = this.fieldSearch.trim().toLocaleLowerCase();
        return this.sourceConfig.queryConfig.fields.filter(field =>
            field.runtimeName.toLocaleLowerCase().includes(search),
        );
    }

    get selectedNames(): string[] {
        return (
            this.sourceConfig.queryConfig.fields
                ?.filter(field => field.selected)
                .map(field => field.runtimeName) ?? []
        );
    }

    ngOnInit() {
        this.applyDefaultFields(this.selectInitialDefaults);
        this.initialFieldSelectionEvent.emit();
    }

    applyDefaultFields(selectDefaults = true) {
        this.fieldSearch = '';
        const oldFields = this.sourceConfig.queryConfig.fields ?? [];
        this.sourceConfig.queryConfig.fields = [];
        this.addAllFields(oldFields);
        if (
            (selectDefaults && !oldFields.length) ||
            (this.automaticFields && !this.selectedNames.length)
        ) {
            this.selectInitialFields();
        }
    }

    addAllFields(checkFields: FieldConfig[] = []) {
        this.sourceConfig.measure.eventSchema.eventProperties
            .sort((a, b) => a.runtimeName.localeCompare(b.runtimeName))
            .forEach(property => {
                // this ensures that dimension properties are not aggregated, this is not possible with the influxdb, See [STREAMPIPES-524]
                if (
                    this.sourceConfig.queryType === 'raw' ||
                    property.propertyScope !== 'DIMENSION_PROPERTY'
                ) {
                    const fieldConfig = checkFields.find(
                        field => field.runtimeName === property.runtimeName,
                    );
                    const isSelected = fieldConfig && fieldConfig.selected;
                    this.addField(property, isSelected, fieldConfig);
                }
            });
    }

    selectInitialFields() {
        this.automaticFields = true;
        this.sourceConfig.queryConfig.fields.forEach((field, index) => {
            if (index < this.MAX_INITIAL_FIELDS) {
                field.selected = true;
            }
        });
    }

    onFieldEdited(): void {
        this.automaticFields = false;
        this.fieldsEdited.emit();
    }

    selectFields(selected: boolean) {
        this.onFieldEdited();
        this.filteredFields.forEach(field => (field.selected = selected));
        this.widgetConfigService.notify({
            refreshData: true,
            refreshView: true,
        });
    }

    addField(
        property: EventPropertyUnion,
        isSelected = false,
        fieldConfig: FieldConfig,
    ) {
        const selection: FieldConfig = {
            ...fieldConfig,
            runtimeName: property.runtimeName,
            selected: isSelected,
            numeric: this.fieldProvider.isNumber(property),
        };
        selection.aggregations =
            fieldConfig && fieldConfig.aggregations
                ? fieldConfig.aggregations
                : [this.findDefaultAggregation(property)];
        this.sourceConfig.queryConfig.fields.push(selection);
    }

    findDefaultAggregation(property: EventPropertyUnion): string {
        if (this.fieldProvider.isNumber(property)) {
            return 'MEAN';
        } else if (
            this.fieldProvider.isBoolean(property) ||
            this.fieldProvider.isDimensionProperty(property) ||
            this.fieldProvider.isString(property)
        ) {
            return 'MODE';
        }
    }
}
