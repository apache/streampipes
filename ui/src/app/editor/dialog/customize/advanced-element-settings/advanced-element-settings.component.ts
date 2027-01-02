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
    Input,
    OnChanges,
} from '@angular/core';
import {
    MatExpansionPanel,
    MatExpansionPanelDescription,
    MatExpansionPanelHeader,
    MatExpansionPanelTitle,
} from '@angular/material/expansion';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import {
    ExtensionDeploymentConfiguration,
    SpServiceTag,
} from '@streampipes/platform-services';
import {
    findUnavailableServiceTags,
    FormFieldComponent,
    SpDeploymentSettingsComponent,
} from '@streampipes/shared-ui';

/**
 * Settings of a pipeline element which most users never change. They are collapsed, but the
 * header always names the selected services so that a restriction is not hidden.
 */
@Component({
    selector: 'sp-advanced-element-settings',
    templateUrl: './advanced-element-settings.component.html',
    styleUrls: ['./advanced-element-settings.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatExpansionPanel,
        MatExpansionPanelDescription,
        MatExpansionPanelHeader,
        MatExpansionPanelTitle,
        MatIcon,
        TranslatePipe,
        FormFieldComponent,
        SpDeploymentSettingsComponent,
    ],
})
export class AdvancedElementSettingsComponent implements OnChanges {
    @Input({ required: true })
    deploymentConfiguration: ExtensionDeploymentConfiguration;

    /**
     * The service tags of the running extensions services.
     */
    @Input({ required: true })
    serviceTags: SpServiceTag[];

    expanded = false;

    ngOnChanges(): void {
        // The element cannot be started in this case, so the cause must be visible. Also applies
        // when a template replaces the configuration; a panel the user opened stays open.
        if (this.unavailableServiceTagNames) {
            this.expanded = true;
        }
    }

    get selectedServiceTagNames(): string {
        return this.toNames(this.deploymentConfiguration.desiredServiceTags);
    }

    get unavailableServiceTagNames(): string {
        return this.toNames(
            findUnavailableServiceTags(
                this.deploymentConfiguration.desiredServiceTags,
                this.serviceTags,
            ),
        );
    }

    private toNames(tags: SpServiceTag[] | undefined): string {
        return (tags ?? []).map(tag => tag.value).join(', ');
    }
}
