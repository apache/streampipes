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

import { DesignerPickerComponent } from '../designer-picker.component';
import { Component, input, output, signal } from '@angular/core';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import { DataExplorerWidgetModel } from '@streampipes/platform-services';
import { IWidget } from '../../../../../chart-shared/models/dataview-dashboard.model';
import { ChartTypePreviewComponent } from '../../../../../chart-shared/components/chart-type-preview/chart-type-preview.component';

type ChartType = IWidget<DataExplorerWidgetModel>;

@Component({
    selector: 'sp-chart-type-picker',
    templateUrl: './chart-type-picker.component.html',
    styleUrl: './chart-type-picker.component.scss',
    imports: [
        DesignerPickerComponent,
        ChartTypePreviewComponent,
        MatIcon,
        TranslatePipe,
    ],
})
export class ChartTypePickerComponent {
    readonly widgets = input.required<ChartType[]>();
    readonly active = input<ChartType>();
    readonly selectType = output<string>();
    readonly open = signal(false);
    readonly preview = signal<ChartType | undefined>(undefined);

    choose(widget: ChartType): void {
        this.open.set(false);
        if (widget.id !== this.active()?.id) {
            this.selectType.emit(widget.id);
        }
    }

    navigate(event: KeyboardEvent, index: number, grid: HTMLElement): void {
        const items = grid.querySelectorAll('button');
        const columns =
            getComputedStyle(grid).gridTemplateColumns.split(' ').length;
        const targets: Record<string, number> = {
            ArrowLeft: index - 1,
            ArrowRight: index + 1,
            ArrowUp: index - columns,
            ArrowDown: index + columns,
            Home: 0,
            End: items.length - 1,
        };
        const target = targets[event.key];
        if (target !== undefined) {
            event.preventDefault();
            items[target]?.focus();
        }
    }
}
