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
import { FieldConfig, SelectedFilter } from '@streampipes/platform-services';
import { FilterSelectionPanelRowPropertySelectionComponent } from './panel-row-property-selection/filter-selection-panel-row-property-selection.component';
import { FilterSelectionPanelRowOperationSelectionComponent } from './panel-row-operation-selection/filter-selection-panel-row-operation-selection.component';
import { FilterSelectionPanelRowValueInputComponent } from './panel-row-value-input/filter-selection-panel-row-value-input.component';
import { FilterSelectionPanelRowValueAutocompleteComponent } from './panel-row-value-input-autocomplete/filter-selection-panel-row-value-autocomplete.component';
import { MatIconButton } from '@angular/material/button';
import { MatFormField } from '@angular/material/form-field';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';

@Component({
    selector: 'sp-filter-selection-panel-row',
    host: { class: 'form-field-small flex-row flex-wrap items-center gap-sm' },
    styles: `
        :host {
            container-type: inline-size;
        }
        .condition {
            flex: 1 1 22rem;
            min-width: 0;
            display: grid;
            grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr) auto;
        }
        @container (width < 22rem) {
            .condition {
                grid-template-columns: auto minmax(0, 1fr) auto;
            }
            .field {
                grid-column: 1 / -1;
            }
        }
    `,
    templateUrl: './filter-selection-panel-row.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FilterSelectionPanelRowPropertySelectionComponent,
        FilterSelectionPanelRowOperationSelectionComponent,
        FilterSelectionPanelRowValueInputComponent,
        FilterSelectionPanelRowValueAutocompleteComponent,
        MatIconButton,
        MatFormField,
        MatSelect,
        MatOption,
        MatIcon,
        TranslatePipe,
    ],
})
export class FilterSelectionPanelRowComponent {
    @Input()
    public filter: SelectedFilter;

    @Input()
    public possibleFields: FieldConfig[];

    @Input()
    public index = 0;

    @Input()
    public tagValues: Map<string, string[]>;

    @Output()
    public update = new EventEmitter<void>();

    @Output()
    public removeFilter = new EventEmitter<number>();

    constructor() {}

    updateParentComponent() {
        this.update.emit();
    }

    remove() {
        this.removeFilter.emit();
    }
}
