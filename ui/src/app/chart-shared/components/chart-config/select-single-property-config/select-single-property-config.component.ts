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
    ChangeDetectionStrategy,
} from '@angular/core';
import { DataExplorerField } from '@streampipes/platform-services';
import { FormFieldComponent } from '@streampipes/shared-ui';
import { MatFormField } from '@angular/material/form-field';
import {
    MatOption,
    MatSelect,
    MatSelectTrigger,
} from '@angular/material/select';
import { FormsModule } from '@angular/forms';

import { NgTemplateOutlet } from '@angular/common';
import { TranslatePipe } from '@ngx-translate/core';

import { ChartFieldLabelComponent } from '../chart-field-label.component';

@Component({
    selector: 'sp-select-single-property-config',
    host: { class: 'flex-row' },
    templateUrl: './select-single-property-config.component.html',
    styleUrls: [],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartFieldLabelComponent,
        NgTemplateOutlet,
        TranslatePipe,
        MatFormField,
        FormFieldComponent,
        MatSelect,
        MatSelectTrigger,
        FormsModule,
        MatOption,
    ],
})
export class SelectSinglePropertyConfigComponent {
    @Output() changeSelectedProperty: EventEmitter<DataExplorerField> =
        new EventEmitter();

    @Input() availableProperties: DataExplorerField[];
    @Input() selectedProperty: DataExplorerField;
    @Input() label: string;

    constructor() {}

    triggerSelectedProperty(fields: DataExplorerField) {
        this.changeSelectedProperty.emit(fields);
    }

    compare(available: DataExplorerField, selected?: DataExplorerField) {
        return available.fullDbName === selected?.fullDbName;
    }
}
