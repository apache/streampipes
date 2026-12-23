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
    ChangeDetectionStrategy,
    Component,
    EventEmitter,
    Input,
    Output,
    ViewChild,
    inject,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatDivider } from '@angular/material/divider';
import { MatFormField } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatMenu, MatMenuTrigger } from '@angular/material/menu';
import { MatOption, MatSelect } from '@angular/material/select';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { FormFieldComponent, SpLabelComponent } from '@streampipes/shared-ui';
import {
    DataColumn,
    DataFilter,
    DataFilterOperator,
    emptyDataFilter,
    filterOperators,
    isFilterComplete,
} from '../dataset-data.model';

/**
 * The filter of the data table: a panel to compose a condition and the
 * labels of the applied one. It only asks for a filter; the parent decides
 * whether it is applied and hands it back.
 */
@Component({
    selector: 'sp-dataset-data-filter',
    templateUrl: './dataset-data-filter.component.html',
    styleUrl: './dataset-data-filter.component.scss',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatButton,
        MatIcon,
        MatFormField,
        MatInput,
        MatSelect,
        MatOption,
        MatMenu,
        MatMenuTrigger,
        MatDivider,
        FormFieldComponent,
        SpLabelComponent,
        FormsModule,
        TranslatePipe,
    ],
})
export class DatasetDataFilterComponent {
    private translateService = inject(TranslateService);

    @Input({ required: true })
    columns: DataColumn[] = [];

    @Input()
    disabled = false;

    /** Asks for this filter; an empty column removes the filter. */
    @Output()
    filterChange = new EventEmitter<DataFilter>();

    @ViewChild('menuTrigger')
    menuTrigger?: MatMenuTrigger;

    /** The filter in the panel, which is only a draft until it is applied. */
    draft: DataFilter = emptyDataFilter();
    labels: string[] = [];
    private appliedFilter: DataFilter = emptyDataFilter();

    /** The filter the table was loaded with. A new object closes the panel. */
    @Input({ required: true })
    set applied(filter: DataFilter) {
        this.appliedFilter = filter;
        this.draft = { ...filter };
        this.labels = this.describe(filter);
        this.menuTrigger?.closeMenu();
    }

    apply(): void {
        this.filterChange.emit(
            isFilterComplete(this.draft, this.draftColumn)
                ? { ...this.draft }
                : emptyDataFilter(),
        );
    }

    reset(): void {
        this.filterChange.emit(emptyDataFilter());
    }

    /** Drops edits in the panel that were not applied. */
    restoreDraft(): void {
        this.draft = { ...this.appliedFilter };
    }

    onColumnChange(): void {
        const column = this.draftColumn;
        if (column && !filterOperators(column).includes(this.draft.operator)) {
            this.draft.operator = '=';
        }
    }

    get filterableColumns(): DataColumn[] {
        return this.columns.filter(
            column =>
                column.kind === 'dimension' ||
                (column.kind === 'measurement' && column.editable),
        );
    }

    get availableOperators(): DataFilterOperator[] {
        return this.draftColumn ? filterOperators(this.draftColumn) : ['='];
    }

    private get draftColumn(): DataColumn | undefined {
        return this.columns.find(column => column.name === this.draft.column);
    }

    private describe(filter: DataFilter): string[] {
        if (!filter.column) {
            return [];
        }
        const operator =
            filter.operator === 'contains'
                ? this.translateService.instant('contains')
                : filter.operator;
        return [`${filter.column} ${operator} ${filter.value}`];
    }
}
