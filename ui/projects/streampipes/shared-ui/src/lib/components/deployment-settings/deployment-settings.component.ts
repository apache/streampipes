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
    inject,
    Input,
    OnChanges,
    OnInit,
    SimpleChanges,
} from '@angular/core';
import {
    ExtensionDeploymentConfiguration,
    ServiceTagService,
    SpServiceTag,
} from '@streampipes/platform-services';
import { FormsModule } from '@angular/forms';
import {
    MatRadioButton,
    MatRadioChange,
    MatRadioGroup,
} from '@angular/material/radio';
import { TranslatePipe } from '@ngx-translate/core';
import { FormFieldComponent } from '../form-field/form-field.component';
import { SearchSelectComponent } from '../search-select/search-select.component';
import { SpAlertBannerComponent } from '../alert-banner/alert-banner.component';

/**
 * The selected service tags none of the given running tags matches.
 */
export function findUnavailableServiceTags(
    selected: SpServiceTag[] | undefined,
    running: SpServiceTag[],
): SpServiceTag[] {
    return (selected ?? []).filter(
        tag =>
            !running.some(
                r => r.prefix === tag.prefix && r.value === tag.value,
            ),
    );
}

/**
 * Lets the user restrict an adapter, a pipeline element or another deployable resource to
 * extensions services which carry certain service tags.
 */
@Component({
    selector: 'sp-deployment-settings',
    host: { class: 'flex-row' },
    templateUrl: './deployment-settings.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatRadioGroup,
        FormsModule,
        MatRadioButton,
        TranslatePipe,
        FormFieldComponent,
        SearchSelectComponent,
        SpAlertBannerComponent,
    ],
})
export class SpDeploymentSettingsComponent implements OnInit, OnChanges {
    private serviceTagService = inject(ServiceTagService);

    @Input()
    deploymentConfiguration: ExtensionDeploymentConfiguration;

    /**
     * The service tags of the running extensions services. Loaded by the component when omitted.
     */
    @Input()
    serviceTags?: SpServiceTag[];

    runningServiceTags: SpServiceTag[] = [];

    /**
     * Whether the tags of the running services are known. Until then no selected tag is reported
     * as unavailable.
     */
    runningServiceTagsLoaded = false;

    deploymentMode = 'all';

    ngOnInit(): void {
        if (this.serviceTags === undefined) {
            this.serviceTagService.getCustomServiceTags().subscribe(res => {
                this.runningServiceTags = res;
                this.runningServiceTagsLoaded = true;
            });
        }
    }

    ngOnChanges(changes: SimpleChanges): void {
        if (changes['deploymentConfiguration']) {
            // Also when the configuration is replaced later, e.g. by resetting a template:
            // the mode must not hide a restriction which would still be saved.
            this.deploymentMode = this.hasDesiredServiceTags ? 'filter' : 'all';
        }
        if (changes['serviceTags'] && this.serviceTags !== undefined) {
            this.runningServiceTags = this.serviceTags;
            this.runningServiceTagsLoaded = true;
        }
    }

    /**
     * The running tags plus the selected ones, so that a selected tag stays visible while no
     * service with this tag is running.
     */
    get selectableServiceTags(): SpServiceTag[] {
        return [...this.runningServiceTags, ...this.notRunningServiceTags];
    }

    /**
     * The selected tags no running service has; empty while the running tags are not loaded.
     */
    get unavailableServiceTags(): SpServiceTag[] {
        return this.runningServiceTagsLoaded ? this.notRunningServiceTags : [];
    }

    private get notRunningServiceTags(): SpServiceTag[] {
        return findUnavailableServiceTags(
            this.deploymentConfiguration.desiredServiceTags,
            this.runningServiceTags,
        );
    }

    /**
     * Without a selected tag the restriction has no effect: the resource runs on any service.
     */
    get hasDesiredServiceTags(): boolean {
        return this.deploymentConfiguration.desiredServiceTags?.length > 0;
    }

    get unavailableServiceTagNames(): string {
        return this.unavailableServiceTags.map(tag => tag.value).join(', ');
    }

    onServiceTagsChange(
        serviceTags: SpServiceTag | SpServiceTag[] | undefined,
    ): void {
        this.deploymentConfiguration.desiredServiceTags = Array.isArray(
            serviceTags,
        )
            ? serviceTags
            : [];
    }

    handleSelectionChange(event: MatRadioChange): void {
        if (event.value === 'all') {
            this.deploymentConfiguration.desiredServiceTags = [];
        }
    }
}
