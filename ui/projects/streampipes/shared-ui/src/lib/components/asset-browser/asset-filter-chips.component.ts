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

import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import { MatTooltip } from '@angular/material/tooltip';
import { SpTableColumnFilterService } from '../sp-table/sp-column-filter/sp-table-column-filter.service';

@Component({
    selector: 'sp-asset-filter-chips',
    imports: [TranslatePipe, MatIcon, MatTooltip],
    changeDetection: ChangeDetectionStrategy.OnPush,
    templateUrl: './asset-filter-chips.component.html',
    styleUrls: ['./asset-filter-chips.component.scss'],
})
export class AssetFilterChipsComponent {
    readonly service = inject(SpTableColumnFilterService);
}
