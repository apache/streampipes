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
    Input,
    OnInit,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    PipelineElementTemplate,
    PipelineElementTemplateService,
    StaticPropertyUnion,
} from '@streampipes/platform-services';
import { PipelineElementTemplateGenerator } from './pipeline-element-template-generator';
import {
    FormFieldComponent,
    SplitSectionComponent,
    SpAlertBannerComponent,
} from '@streampipes/shared-ui';
import { MatFormField, MatHint } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { FormsModule } from '@angular/forms';
import { PipelineElementTemplateConfigItemComponent } from './pipeline-element-template-config-item/pipeline-element-template-config-item.component';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import { PipelineElementTemplatePipe } from './pipeline-element-template.pipe';
import { isCoreManagedStaticProperty } from '../static-properties/core-managed-static-property';

@Component({
    selector: 'sp-pipeline-element-template-config',
    templateUrl: './pipeline-element-template-config.component.html',
    styleUrls: ['./pipeline-element-template-config.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SplitSectionComponent,
        SpAlertBannerComponent,
        FormFieldComponent,
        MatFormField,
        MatInput,
        FormsModule,
        MatHint,
        PipelineElementTemplateConfigItemComponent,
        MatIconButton,
        MatIcon,
        TranslatePipe,
        PipelineElementTemplatePipe,
    ],
})
export class PipelineElementTemplateConfigComponent implements OnInit {
    private pipelineElementTemplateService = inject(
        PipelineElementTemplateService,
    );

    @Input()
    template: PipelineElementTemplate;

    @Input()
    templateConfigs: Map<string, any>[] = [];

    @Input()
    appId: string;

    @Input()
    staticProperties: StaticPropertyUnion[];

    existingTemplates: PipelineElementTemplate[] = [];

    /** The static properties a template can hold; core-managed properties are left out. */
    templateStaticProperties: StaticPropertyUnion[] = [];

    ngOnInit(): void {
        this.loadTemplates();
        this.template.basePipelineElementAppId = this.appId;
        this.templateStaticProperties = this.staticProperties.filter(
            sp => !isCoreManagedStaticProperty(this.appId, sp),
        );
        this.templateStaticProperties.forEach(sp => {
            this.templateConfigs.push(
                new PipelineElementTemplateGenerator(sp).toTemplateValue(),
            );
        });
    }

    loadTemplates() {
        this.pipelineElementTemplateService
            .getPipelineElementTemplates(this.appId)
            .subscribe(templates => {
                this.existingTemplates = templates;
            });
    }

    deleteTemplate(templateId: string) {
        this.pipelineElementTemplateService
            .deletePipelineElementTemplate(templateId)
            .subscribe(_result => this.loadTemplates());
    }
}
