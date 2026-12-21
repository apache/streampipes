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
    ChangeDetectionStrategy,
    ElementRef,
    Input,
    output,
    ViewChild,
    viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { MatCheckbox } from '@angular/material/checkbox';
import { QueryConfig, SourceConfig } from '@streampipes/platform-services';
import { FormFieldComponent } from '@streampipes/shared-ui';
import { ChartSettingsSectionComponent } from '../../../../../chart-shared/components/chart-config/settings-section.component';
import { MatFormField } from '@angular/material/form-field';
import {
    MatButtonToggle,
    MatButtonToggleGroup,
} from '@angular/material/button-toggle';
import { MatInput } from '@angular/material/input';
import { AggregateConfigurationComponent } from './aggregate-configuration/aggregate-configuration.component';
import { FillConfigurationComponent } from './fill-configuration/fill-configuration.component';

export const DEFAULT_RAW_LIMIT = 100;

@Component({
    selector: 'sp-query-configuration',
    templateUrl: './query-configuration.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartSettingsSectionComponent,
        FormsModule,
        TranslatePipe,
        MatCheckbox,
        MatButtonToggleGroup,
        MatButtonToggle,
        MatFormField,
        MatInput,
        FormFieldComponent,
        AggregateConfigurationComponent,
        FillConfigurationComponent,
    ],
    styles: `
        .query-modes mat-button-toggle {
            flex: 1 1 auto;
        }

        .query-help {
            color: var(--color-text-2);
        }

        .query-pagination {
            display: grid;
            grid-template-columns: repeat(
                auto-fit,
                minmax(min(100%, 9rem), 1fr)
            );
            gap: var(--space-sm);
        }
    `,
})
export class QueryConfigurationComponent {
    @Input({ required: true }) sourceConfig: SourceConfig;
    readonly modeChanged = output<void>();
    readonly refresh = output<void>();
    private readonly section = viewChild.required(
        ChartSettingsSectionComponent,
    );

    changeMode(): void {
        if (this.sourceConfig.queryType === 'raw') {
            this.ensureRawPaging(this.sourceConfig.queryConfig);
        }
        this.modeChanged.emit();
    }
    @ViewChild('limitInput') limitInput?: ElementRef<HTMLInputElement>;

    editLimit(): void {
        const input = this.limitInput?.nativeElement;
        if (!input) return;
        this.section().open();
        input.focus();
        input.select();
    }

    updatePaging(key: 'limit' | 'page', input: HTMLInputElement): void {
        const query = this.sourceConfig.queryConfig;
        const value = input.valueAsNumber;
        // An empty page or limit would disable paging on the next refresh.
        if (!Number.isSafeInteger(value) || value < 1) {
            input.value = String(query[key] ?? '');
            return;
        }
        if (value === query[key] && query.limit && query.page) return;
        query[key] = value;
        this.ensureRawPaging(query);
        this.refresh.emit();
    }

    private ensureRawPaging(query: QueryConfig): void {
        query.page ||= 1;
        query.limit ||= DEFAULT_RAW_LIMIT;
    }
}
