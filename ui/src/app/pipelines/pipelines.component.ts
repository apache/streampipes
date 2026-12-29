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
    inject,
    OnDestroy,
    OnInit,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    FunctionId,
    FunctionsService,
    Pipeline,
    PipelineService,
    PipelineSummaryDto,
} from '@streampipes/platform-services';
import {
    CurrentUserService,
    SpAssetBrowserService,
    SpBasicViewComponent,
    SpBreadcrumbService,
    SpPageHeaderComponent,
} from '@streampipes/shared-ui';
import { Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { UserPrivilege } from '../core/auth/user-privilege.enum';
import { SpPipelineRoutes } from './pipelines.breadcrumb';
import { UserRole } from '../core/auth/user-role.enum';
import { Subscription } from 'rxjs';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatTooltip } from '@angular/material/tooltip';
import { PipelineOverviewComponent } from './components/pipeline-overview/pipeline-overview.component';
import { FunctionsOverviewComponent } from './components/functions-overview/functions-overview.component';
import { TranslatePipe } from '@ngx-translate/core';
import { MatTab, MatTabGroup, MatTabLabel } from '@angular/material/tabs';
import { AsyncPipe } from '@angular/common';
import { MatIcon } from '@angular/material/icon';

@Component({
    selector: 'sp-pipelines',
    templateUrl: './pipelines.component.html',
    styleUrls: ['./pipelines.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpBasicViewComponent,
        MatButton,
        MatIconButton,
        MatTooltip,
        SpPageHeaderComponent,
        PipelineOverviewComponent,
        FunctionsOverviewComponent,
        TranslatePipe,
        MatTab,
        MatTabGroup,
        MatTabLabel,
        AsyncPipe,
        MatIcon,
    ],
})
export class PipelinesComponent implements OnInit, OnDestroy {
    pipeline: Pipeline;
    pipelines: PipelineSummaryDto[] = [];
    starting = false;
    stopping = false;

    pipelinesReady = false;
    hasPipelineWritePrivileges = false;

    functions: FunctionId[] = [];
    functionsReady = false;
    isAdminRole = false;

    user$: Subscription;

    private pipelineService = inject(PipelineService);
    private currentUserService = inject(CurrentUserService);
    private authService = inject(AuthService);
    private router = inject(Router);
    private functionsService = inject(FunctionsService);
    private breadcrumbService = inject(SpBreadcrumbService);
    readonly assetFilterService = inject(SpAssetBrowserService);

    readonly pageHeaderAssetLinkType$ =
        this.assetFilterService.getAssetLinkType$('pipeline');

    ngOnInit() {
        this.breadcrumbService.updateBreadcrumb(
            this.breadcrumbService.getRootLink(SpPipelineRoutes.BASE),
        );
        this.user$ = this.currentUserService.user$.subscribe(_user => {
            this.hasPipelineWritePrivileges = this.authService.hasRole(
                UserPrivilege.PRIVILEGE_WRITE_PIPELINE,
            );
            this.isAdminRole = this.authService.hasRole(UserRole.ROLE_ADMIN);
        });
        this.getPipelines();
        this.getFunctions();
    }

    getFunctions() {
        if (this.isAdminRole) {
            this.functionsService.getActiveFunctions().subscribe(functions => {
                this.functions = functions.map(f => f.functionId).sort();
                this.functionsReady = true;
            });
        }
    }

    getPipelines() {
        this.pipelineService.getPipelineSummary().subscribe(resourceSummary => {
            this.pipelines = resourceSummary.resources.sort((a, b) =>
                a.name.localeCompare(b.name),
            );
            this.pipelinesReady = true;
        });
    }

    navigateToPipelineEditor() {
        this.router.navigate(['pipelines', 'create']);
    }

    ngOnDestroy() {
        this.user$?.unsubscribe();
    }
}
