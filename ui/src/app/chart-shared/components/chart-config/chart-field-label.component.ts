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

import { Component, computed, input } from '@angular/core';
import { DataExplorerField } from '@streampipes/platform-services';

export function chartFieldLabel(field?: DataExplorerField): string {
    if (!field) return '';
    const name = field.runtimeName || field.fullDbName;
    return field.aggregation ? `${name} · ${field.aggregation}` : name;
}

@Component({
    host: { '[attr.title]': 'label()' },
    selector: 'sp-chart-field-label',
    template: `
        <span>{{ field().runtimeName || field().fullDbName }}</span>
        @if (field().aggregation; as aggregation) {
            <small>{{ ' · ' + aggregation }}</small>
        }
    `,
    styles: `
        :host {
            overflow-wrap: anywhere;
        }
        span {
            font-weight: var(--font-weight-medium);
        }
        small {
            color: var(--color-text-2);
            font-size: var(--font-size-xs);
            white-space: nowrap;
        }
        :host(.compact) {
            display: flex;
            align-items: baseline;
            gap: var(--space-2xs);
            padding-inline-end: var(--space-xs);
        }
        :host(.compact) span {
            overflow: hidden;
            white-space: nowrap;
            text-overflow: ellipsis;
        }
    `,
})
export class ChartFieldLabelComponent {
    readonly field = input.required<DataExplorerField>();
    protected readonly label = computed(() => chartFieldLabel(this.field()));
}
