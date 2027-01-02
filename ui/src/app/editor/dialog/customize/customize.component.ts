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
    AfterViewInit,
    ChangeDetectorRef,
    Component,
    Input,
    OnInit,
    ViewEncapsulation,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    InvocablePipelineElementUnion,
    PipelineElementConfig,
    PipelineElementConfigurationStatus,
} from '../../model/editor.model';
import {
    DialogRef,
    InputSchemaPanelComponent,
    PipelineElementDocumentationComponent,
} from '@streampipes/shared-ui';
import { JsplumbService } from '../../services/jsplumb.service';
import {
    DataProcessorInvocation,
    DataSinkInvocation,
    EventSchema,
    ExtensionDeploymentConfiguration,
    PipelineElementTemplate,
    PipelineElementTemplateService,
    ServiceTagService,
    SpServiceTag,
    StaticPropertyUnion,
} from '@streampipes/platform-services';
import {
    FormsModule,
    ReactiveFormsModule,
    UntypedFormBuilder,
    UntypedFormGroup,
} from '@angular/forms';
import { ConfigurationInfo } from '../../../connect/model/ConfigurationInfo';
import { PipelineStyleService } from '../../services/pipeline-style.service';
import { StaticPropertyUtilService } from '../../../core-ui/static-properties/static-property-util.service';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { StaticPropertyComponent } from '../../../core-ui/static-properties/static-property.component';
import { OutputStrategyComponent } from '../../components/output-strategy/output-strategy.component';
import { PipelineElementTemplateConfigComponent } from '../../../core-ui/pipeline-element-template-config/pipeline-element-template-config.component';
import { MatDivider } from '@angular/material/divider';
import { MatButton } from '@angular/material/button';
import { TranslatePipe } from '@ngx-translate/core';
import { MatIcon } from '@angular/material/icon';
import { AdvancedElementSettingsComponent } from './advanced-element-settings/advanced-element-settings.component';
import { isCoreManagedStaticProperty } from '../../../core-ui/static-properties/core-managed-static-property';

@Component({
    selector: 'sp-customize-pipeline-element',
    templateUrl: './customize.component.html',
    styleUrls: ['./customize.component.scss'],
    encapsulation: ViewEncapsulation.None,
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatFormField,
        MatLabel,
        MatSelect,
        MatOption,
        MatSlideToggle,
        FormsModule,
        InputSchemaPanelComponent,
        ReactiveFormsModule,
        StaticPropertyComponent,
        OutputStrategyComponent,
        PipelineElementTemplateConfigComponent,
        PipelineElementDocumentationComponent,
        MatDivider,
        MatButton,
        TranslatePipe,
        MatIcon,
        AdvancedElementSettingsComponent,
    ],
})
export class CustomizeComponent implements OnInit, AfterViewInit {
    private dialogRef = inject<DialogRef<CustomizeComponent>>(DialogRef);
    private jsPlumbService = inject(JsplumbService);
    private fb = inject(UntypedFormBuilder);
    private changeDetectorRef = inject(ChangeDetectorRef);
    private pipelineElementTemplateService = inject(
        PipelineElementTemplateService,
    );
    private pipelineStyleService = inject(PipelineStyleService);
    private staticPropertyUtils = inject(StaticPropertyUtilService);
    private serviceTagService = inject(ServiceTagService);

    @Input()
    pipelineElement: PipelineElementConfig;

    cachedPipelineElement: InvocablePipelineElementUnion;
    eventSchemas: EventSchema[] = [];

    displayRecommended = true;
    _showDocumentation = false;

    selection: any;
    invalid: any;
    sepa: any;

    parentForm: UntypedFormGroup;
    formValid: boolean;
    viewInitialized = false;

    isDataProcessor = false;
    originalDialogWidth: string | number;
    completedStaticProperty: ConfigurationInfo;

    availableTemplates: PipelineElementTemplate[];
    selectedTemplate: any = false;
    templateMode = false;
    template: PipelineElementTemplate;
    templateConfigs: Map<string, any>[] = [];
    completedConfigurations: ConfigurationInfo[] = [];
    /**
     * The service tags of the running extensions services, undefined until they are loaded.
     */
    serviceTags?: SpServiceTag[];

    ngOnInit(): void {
        this.originalDialogWidth = this.dialogRef.currentConfig().width;
        this.cachedPipelineElement = this.withDeploymentConfiguration(
            this.jsPlumbService.clone(
                this.pipelineElement.payload,
            ) as InvocablePipelineElementUnion,
        );
        this.completedConfigurations =
            this.staticPropertyUtils.initializeCompletedConfigurations(
                this.cachedPipelineElement.staticProperties,
            );
        this.serviceTagService.getCustomServiceTags().subscribe({
            next: tags => (this.serviceTags = tags),
            // Without the running tags, treat the configured ones as available instead of
            // reporting them as missing.
            error: () =>
                (this.serviceTags = [
                    ...this.cachedPipelineElement.deploymentConfiguration
                        .desiredServiceTags,
                ]),
        });
        this.isDataProcessor =
            this.cachedPipelineElement instanceof DataProcessorInvocation;
        this.cachedPipelineElement.inputStreams.forEach(is => {
            this.eventSchemas = this.eventSchemas.concat(is.eventSchema);
        });
        this.formValid =
            this.pipelineElement.settings.completed ===
            PipelineElementConfigurationStatus.OK;

        this.parentForm = this.fb.group({});

        this.parentForm.valueChanges.subscribe(_v => {});

        this.parentForm.statusChanges.subscribe(_status => {
            this.formValid = this.viewInitialized && this.parentForm.valid;
        });
        this.loadPipelineElementTemplates();
    }

    loadPipelineElementTemplates() {
        this.pipelineElementTemplateService
            .getPipelineElementTemplates(this.cachedPipelineElement.appId)
            .subscribe(templates => {
                this.availableTemplates = templates;
            });
    }

    close() {
        this.dialogRef.close();
    }

    save() {
        this.pipelineElement.payload = this.cachedPipelineElement;
        this.pipelineStyleService.updatePeConfigurationStatus(
            this.pipelineElement,
            PipelineElementConfigurationStatus.OK,
        );
        this.pipelineElement.payload.configured = true;
        this.dialogRef.close(this.pipelineElement);
    }

    set showDocumentation(value: boolean) {
        if (value) {
            this.dialogRef.changeDialogSize({ width: '90vw' });
        } else {
            this.dialogRef.changeDialogSize({
                width: this.originalDialogWidth,
            });
        }
        this._showDocumentation = value;
    }

    get showDocumentation(): boolean {
        return this._showDocumentation;
    }

    ngAfterViewInit(): void {
        this.viewInitialized = true;
        this.formValid = this.viewInitialized && this.parentForm.valid;
        this.changeDetectorRef.detectChanges();
    }

    /**
     * The static properties shown in the dialog. Core-managed properties are hidden; they stay in
     * cachedPipelineElement.staticProperties and are saved unchanged.
     */
    get visibleStaticProperties(): StaticPropertyUnion[] {
        return this.cachedPipelineElement.staticProperties.filter(
            sp =>
                !isCoreManagedStaticProperty(
                    this.cachedPipelineElement.appId,
                    sp,
                ),
        );
    }

    /**
     * The service selection is only offered when there is something to select: a running service
     * with a custom service tag, or a restriction which was configured earlier. It appears once the running tags are loaded.
     */
    get showDeploymentSettings(): boolean {
        return (
            this.serviceTags !== undefined &&
            (this.serviceTags.length > 0 ||
                this.cachedPipelineElement.deploymentConfiguration
                    .desiredServiceTags.length > 0)
        );
    }

    /**
     * Every element shown in the dialog needs a deployment configuration, also one which replaces
     * the first one when a template is loaded or reset.
     */
    private withDeploymentConfiguration(
        element: InvocablePipelineElementUnion,
    ): InvocablePipelineElementUnion {
        element.deploymentConfiguration ??=
            new ExtensionDeploymentConfiguration();
        element.deploymentConfiguration.desiredServiceTags ??= [];
        return element;
    }

    triggerUpdate(configurationInfo: ConfigurationInfo) {
        this.completedStaticProperty = { ...configurationInfo };
    }

    updateCompletedConfiguration(configurationInfo: ConfigurationInfo) {
        this.staticPropertyUtils.updateCompletedConfiguration(
            configurationInfo,
            this.completedConfigurations,
        );
        this.completedConfigurations = [...this.completedConfigurations];
    }

    triggerTemplateMode() {
        this.template = new PipelineElementTemplate();
        this.templateMode = true;
    }

    saveTemplate() {
        this.template.templateConfigs = this.convert(this.templateConfigs);
        this.pipelineElementTemplateService
            .storePipelineElementTemplate(this.template)
            .subscribe(_result => {
                this.loadPipelineElementTemplates();
                this.templateMode = false;
            });
    }

    convert(templateConfigs: Map<string, any>[]): Record<string, any>[] {
        return templateConfigs.map(map => {
            const obj: Record<string, any> = {};
            map.forEach((value, key) => {
                obj[key] = value;
            });
            return obj;
        });
    }

    cancelTemplateMode() {
        this.templateMode = false;
    }

    loadTemplate(event: any) {
        if (!event.value) {
            this.cachedPipelineElement = this.withDeploymentConfiguration(
                this.jsPlumbService.clone(
                    this.pipelineElement.payload,
                ) as InvocablePipelineElementUnion,
            );
            this.selectedTemplate = false;
        } else {
            this.selectedTemplate = event.value;
            if (this.cachedPipelineElement instanceof DataProcessorInvocation) {
                this.pipelineElementTemplateService
                    .getConfiguredDataProcessorForTemplate(
                        event.value.elementId,
                        this.cachedPipelineElement,
                    )
                    .subscribe(pe => {
                        this.cachedPipelineElement =
                            this.withDeploymentConfiguration(
                                pe as InvocablePipelineElementUnion,
                            );
                    });
            } else {
                this.pipelineElementTemplateService
                    .getConfiguredDataSinkForTemplate(
                        event.value.elementId,
                        this.cachedPipelineElement as DataSinkInvocation,
                    )
                    .subscribe(pe => {
                        this.cachedPipelineElement =
                            this.withDeploymentConfiguration(
                                pe as InvocablePipelineElementUnion,
                            );
                    });
            }
        }
    }
    isProcessor(
        element: InvocablePipelineElementUnion,
    ): element is DataProcessorInvocation {
        return element instanceof DataProcessorInvocation;
    }
}
