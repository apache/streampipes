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
    computed,
    input,
} from '@angular/core';

/**
 * Section title with the heading mark: a solid primary bar along the title
 * and description that opens every titled section (DESIGN.md, "The Heading
 * Mark Rule"). Used by `sp-split-section` and `sp-basic-inner-panel`.
 */
@Component({
    selector: 'sp-basic-header-title-component',
    templateUrl: './header-title.component.html',
    styleUrls: ['./header-title.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SpBasicHeaderTitleComponent {
    readonly title = input<string>();
    readonly description = input<string>();
    readonly level = input<1 | 2 | 3>(1);
    readonly margin = input<string>();

    /** Section headings sit below the page title (h1). */
    readonly ariaLevel = computed(() => (this.level() === 3 ? 3 : 2));

    readonly resolvedMargin = computed(() => {
        const margin = this.margin();
        if (margin) return margin;
        switch (this.level()) {
            case 1:
                return '20px 0px';
            case 2:
                return '10px 0px';
            default:
                return '5px 0px';
        }
    });
}
