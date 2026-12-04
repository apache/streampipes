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
    model,
} from '@angular/core';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import { SpBasicHeaderTitleComponent } from '../basic-header-title/header-title.component';

/**
 * Spacing of the panel body.
 * - `default`: form content, padded like the body of `sp-overview-card`.
 * - `compact`: lists and rows that bring their own spacing.
 * - `none`: content that runs to the panel edge, such as a table or a preview.
 *
 * `compact` and `none` separate the body from the header with a divider.
 */
export type SpInnerPanelPadding = 'default' | 'compact' | 'none';

/**
 * Bordered container for a titled block of content inside a page or a wizard
 * step. Its title, with the heading mark, is the same component that
 * `sp-split-section` uses; the surface is flat and bordered like
 * `sp-overview-card`.
 */
@Component({
    selector: 'sp-basic-inner-panel',
    templateUrl: './basic-inner-panel.component.html',
    styleUrls: ['./basic-inner-panel.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [MatIcon, TranslatePipe, SpBasicHeaderTitleComponent],
})
export class SpBasicInnerPanelComponent {
    private static nextId = 0;

    readonly contentId = `sp-basic-inner-panel-content-${SpBasicInnerPanelComponent.nextId++}`;

    readonly panelTitle = input<string>();
    readonly description = input<string>();
    /**
     * Title level: 2 for panels that are sections of a page or wizard step,
     * 3 for panels nested in a section or placed side by side.
     */
    readonly level = input<2 | 3>(2);
    readonly showTitle = input(true);
    readonly hideToolbar = input(false);
    readonly padding = input<SpInnerPanelPadding>('default');

    readonly collapsible = input(false);
    readonly collapsed = model(false);
    readonly collapseButtonAriaLabel = input('Toggle panel');

    /** @deprecated Use `padding`. A value given here overrides it. */
    readonly innerPadding = input<string>();
    /** @deprecated Space panels from the parent, e.g. with `flex-col gap-lg`. */
    readonly outerMargin = input<string>();
    /** @deprecated The header sizes to its content; this sets its minimum height. */
    readonly headerHeight = input<string>();
    /** @deprecated Has no effect; the header no longer has a tinted band. */
    readonly headerBackground = input(true);

    readonly isCollapsed = computed(
        () => this.collapsible() && this.collapsed(),
    );

    readonly divided = computed(
        () => this.padding() !== 'default' || this.innerPadding() !== undefined,
    );

    toggleCollapse(): void {
        if (!this.collapsible()) return;
        this.collapsed.update(collapsed => !collapsed);
    }
}
