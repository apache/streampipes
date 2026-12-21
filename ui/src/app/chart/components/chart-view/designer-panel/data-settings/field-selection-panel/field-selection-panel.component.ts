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
    viewChild,
    EventEmitter,
    input,
    computed,
    linkedSignal,
    Output,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import { FieldConfig, SourceConfig } from '@streampipes/platform-services';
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
export class FieldSelectionPanelComponent {
    readonly section = viewChild.required(ChartSettingsSectionComponent);

    private widgetConfigService = inject(ChartConfigurationService);

    readonly fields = input.required<FieldConfig[]>();
    readonly queryType = input.required<SourceConfig['queryType']>();
    @Output() fieldsEdited = new EventEmitter<void>();
    readonly fieldSearch = linkedSignal({
        source: this.fields,
        computation: () => '',
    });
    readonly filteredFields = computed(() => {
        const search = this.fieldSearch().trim().toLocaleLowerCase();
        return search
            ? this.fields().filter(field =>
                  field.runtimeName.toLocaleLowerCase().includes(search),
              )
            : this.fields();
    });

    get selectedCount(): number {
        return this.fields().filter(field => field.selected).length;
    }

    selectFields(selected: boolean) {
        this.filteredFields().forEach(field => (field.selected = selected));
        this.fieldsEdited.emit();
        this.widgetConfigService.notify({
            refreshData: true,
            refreshView: true,
        });
    }
}
