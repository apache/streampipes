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
    inject,
    input,
} from '@angular/core';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { PipelineOwner } from '@streampipes/platform-services';
import { PIPELINE_OWNER_ROUTES } from '../../services/pipeline-owner-routes';

@Component({
    selector: 'sp-pipeline-owner-link',
    imports: [MatIcon, MatTooltip, RouterLink, TranslatePipe],
    changeDetection: ChangeDetectionStrategy.OnPush,
    templateUrl: './pipeline-owner-link.component.html',
    styleUrl: './pipeline-owner-link.component.scss',
})
export class PipelineOwnerLinkComponent {
    readonly owner = input.required<PipelineOwner>();
    private readonly routes: Record<string, string> = {
        adapter: '/connect/details',
        ...inject(PIPELINE_OWNER_ROUTES, { optional: true }),
    };
    readonly route = computed(() => this.routes[this.owner().resourceType]);
}
