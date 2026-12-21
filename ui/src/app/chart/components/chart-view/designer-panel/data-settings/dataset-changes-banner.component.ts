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

import { Component, Input, output } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { TranslatePipe } from '@ngx-translate/core';
import { SpAlertBannerComponent } from '@streampipes/shared-ui';
import { DatasetChanges } from './dataset-reconciliation';

@Component({
    selector: 'sp-dataset-changes-banner',
    templateUrl: './dataset-changes-banner.component.html',
    imports: [MatButton, TranslatePipe, SpAlertBannerComponent],
    styles: `
        .change-summary {
            max-block-size: min(8rem, 24vh);
            overflow-y: auto;
        }
    `,
})
export class DatasetChangesBannerComponent {
    @Input({ required: true }) change: DatasetChanges;
    @Input() canUndo = false;
    @Input() canGroup = false;
    @Input() activeSimpleFilters = false;
    readonly review = output<'field' | 'filter' | 'group'>();
    readonly undo = output<void>();
    readonly dismiss = output<void>();
}
