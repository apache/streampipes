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

import { ChangeDetectionStrategy, Component, Input } from '@angular/core';

@Component({
    selector: 'sp-label',
    templateUrl: './sp-label.component.html',
    changeDetection: ChangeDetectionStrategy.OnPush,
    styleUrls: ['./sp-label.component.scss'],
    host: {
        '[attr.data-tone]': "color ? null : (tone || 'neutral')",
        '[style.--sp-label-color]': 'labelColor',
    },
})
export class SpLabelComponent {
    @Input() labelText: string | number;
    @Input() icon?: string;
    @Input() minWidth?: string;
    @Input() tone?: 'success' | 'warning' | 'error' | 'info' | 'neutral';
    @Input() color?: string;

    protected get labelColor(): string {
        return this.color || `var(--color-${this.tone || 'neutral'})`;
    }
}
