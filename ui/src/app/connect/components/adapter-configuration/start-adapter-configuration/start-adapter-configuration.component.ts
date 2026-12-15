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
    EventEmitter,
    inject,
    Input,
    OnInit,
    Output,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    AdapterDescription,
    AdapterService,
    ManagedOutputsService,
    DataSinkInvocation,
    OutputSink,
    EventSchema,
    Permission,
    ReduceEventRateRule,
    RemoveDuplicateRule,
    SpAssetTreeNode,
    UserInfo,
} from '@streampipes/platform-services';
import {
    FormsModule,
    ReactiveFormsModule,
    UntypedFormBuilder,
    UntypedFormControl,
    UntypedFormGroup,
    Validators,
} from '@angular/forms';
import { MatStepper } from '@angular/material/stepper';
import { AdapterStartedDialog } from '../../../dialog/adapter-started/adapter-started-dialog.component';
import {
    AssetLinkConfigurationComponent,
    CurrentUserService,
    DialogService,
    FormFieldComponent,
    PanelType,
    SpBasicInnerPanelComponent,
    SpSplitButtonAction,
    SpSplitButtonComponent,
} from '@streampipes/shared-ui';
import { tap } from 'rxjs';
import { setAdapterDatasetDefaults } from '../../../model/adapter-dataset-sink';
import { ValidateName } from '../../../../core-ui/static-properties/input.validator';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { UserPrivilege } from '../../../../core/auth/user-privilege.enum';
import { UserRole } from '../../../../core/auth/user-role.enum';
import { MatError, MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { SpAdapterOptionsPanelComponent } from './adapter-options-panel/adapter-options-panel.component';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatTooltip } from '@angular/material/tooltip';
import { MatButton } from '@angular/material/button';

import { OutputSinksComponent } from '../../../../editor/components/output-sinks/output-sinks.component';

@Component({
    selector: 'sp-start-adapter-configuration',
    host: { class: 'flex-row' },
    templateUrl: './start-adapter-configuration.component.html',
    styleUrls: ['./start-adapter-configuration.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FormsModule,
        ReactiveFormsModule,
        SpBasicInnerPanelComponent,
        FormFieldComponent,
        MatFormField,
        MatInput,
        MatError,
        SpAdapterOptionsPanelComponent,
        OutputSinksComponent,
        AssetLinkConfigurationComponent,
        MatSelect,
        MatOption,
        MatTooltip,
        MatButton,
        SpSplitButtonComponent,
        TranslatePipe,
    ],
})
export class StartAdapterConfigurationComponent implements OnInit {
    adapterStorageActions: SpSplitButtonAction[] = [
        {
            label: 'Store',
            action: 'store',
            icon: 'save',
        },
    ];

    private dialogService = inject(DialogService);
    private formBuilder = inject(UntypedFormBuilder);
    private readonly adapterService = inject(AdapterService);
    private translateService = inject(TranslateService);
    private currentUserService = inject(CurrentUserService);

    /**
     * Adapter description the selected format is added to
     */
    @Input() adapterDescription: AdapterDescription;

    @Input() eventSchema: EventSchema;

    @Input() isEditMode: boolean;
    @Input() permission?: Permission;
    @Input() addToAssets = true;

    /**
     * Cancels the adapter configuration process
     */
    @Output() cancelEmitter: EventEmitter<boolean> = new EventEmitter();

    /**
     * Is called when the adapter was created
     */
    @Output() adapterStartedEmitter: EventEmitter<void> =
        new EventEmitter<void>();
    /**
     * Go to next configuration step when this is complete
     */
    @Output() goBackEmitter: EventEmitter<MatStepper> = new EventEmitter();

    @Output() updateAdapterEmitter: EventEmitter<void> =
        new EventEmitter<void>();

    /**
     * The form group to validate the configuration for the format
     */
    startAdapterForm: UntypedFormGroup;

    startAdapterSettingsFormValid = false;

    currentUser: UserInfo;

    private cachedDuplicateRule: RemoveDuplicateRule = null;
    private cachedEventRateRule: ReduceEventRateRule | null;

    showCode = false;
    showAsset = false;
    @Input() selectedAssets: SpAssetTreeNode[] = [];
    @Input() deselectedAssets: SpAssetTreeNode[] = [];
    @Input() originalAssets: SpAssetTreeNode[] = [];

    isAssetAdmin = false;
    canWritePipelines = false;

    private readonly managedOutputs = inject(ManagedOutputsService);
    outputRevision?: string;
    outputsUnavailable = false;
    private outputsChanged = false;
    outputSinks: OutputSink[] = [];

    updateSinks(items: OutputSink[]): void {
        this.outputSinks = items;
        this.outputsChanged = true;
    }

    ngOnInit(): void {
        this.showAsset = this.isEditMode;
        this.currentUser = this.currentUserService.getCurrentUser();
        this.isAssetAdmin = this.currentUserService.hasRole(
            UserRole.ROLE_ASSET_ADMIN,
        );
        this.canWritePipelines = this.currentUserService.hasRole(
            UserPrivilege.PRIVILEGE_WRITE_PIPELINE,
        );
        if (this.isEditMode && this.canWritePipelines) {
            this.managedOutputs
                .read(
                    this.adapterService.outputsUrl(
                        this.adapterDescription.elementId,
                    ),
                )
                .subscribe({
                    next: view => {
                        const output = view.outputs.find(
                            item => item.target.key === 'output',
                        );
                        if (view.editable && output) {
                            this.outputSinks = output.sinks;
                            this.outputRevision = view.revision;
                        } else {
                            this.outputsUnavailable = true;
                        }
                    },
                    error: () => (this.outputsUnavailable = true),
                });
        }
        this.startAdapterForm = this.formBuilder.group({});
        this.startAdapterForm.addControl(
            'adapterName',
            new UntypedFormControl(this.adapterDescription.name, [
                Validators.required,
                Validators.minLength(3),
                Validators.maxLength(40),
                ValidateName(),
            ]),
        );
        this.startAdapterForm.valueChanges.subscribe(
            v => (this.adapterDescription.name = v.adapterName),
        );
        this.startAdapterForm.statusChanges.subscribe(() => {
            this.startAdapterSettingsFormValid = this.startAdapterForm.valid;
        });
        this.startAdapterSettingsFormValid = this.startAdapterForm.valid;
    }

    readonly prepareOutputSink = (sink: DataSinkInvocation, editing: boolean) =>
        this.adapterService.prepareOutputSink(this.eventSchema, sink).pipe(
            tap(prepared => {
                if (!editing)
                    setAdapterDatasetDefaults(
                        prepared,
                        this.adapterDescription.name,
                    );
            }),
        );

    public editAdapter(startAdapterAfterUpdate = false) {
        const dialogRef = this.dialogService.open(AdapterStartedDialog, {
            panelType: PanelType.STANDARD_PANEL,
            title: this.translateService.instant('Edit adapter'),
            width: '70vw',
            data: {
                adapter: this.adapterDescription,
                editMode: true,
                outputs:
                    this.outputsChanged && this.outputRevision
                        ? {
                              revision: this.outputRevision,
                              sinks: this.outputSinks.map(
                                  item => item.configuration,
                              ),
                          }
                        : undefined,
                startAdapterAfterUpdate,
                permission: this.permission,
                addToAssets: this.addToAssets,
                selectedAssets: this.selectedAssets,
                deselectedAssets: this.deselectedAssets,
                originalAssets: this.originalAssets,
            },
        });

        dialogRef.afterClosed().subscribe(result => {
            if (result !== 'KeepEditing') {
                this.adapterStartedEmitter.emit();
            }
        });
    }

    public startAdapter(startAdapterNow: boolean) {
        const dialogRef = this.dialogService.open(AdapterStartedDialog, {
            panelType: PanelType.STANDARD_PANEL,
            title: this.translateService.instant('Adapter generation'),
            width: '70vw',
            data: {
                adapter: this.adapterDescription,
                sinks: this.outputSinks.map(item => item.configuration),
                editMode: false,
                startAdapterNow,
                selectedAssets: this.selectedAssets,
            },
        });

        dialogRef.afterClosed().subscribe(() => {
            this.adapterStartedEmitter.emit();
        });
    }

    onCreateAdapterActionSelected(action: SpSplitButtonAction): void {
        this.startAdapter(action.action !== 'store');
    }

    onEditAdapterActionSelected(action: SpSplitButtonAction): void {
        this.editAdapter(action.action !== 'store');
    }

    onSelectedAssetsChange(updatedAssets: SpAssetTreeNode[]): void {
        this.selectedAssets = updatedAssets;
    }

    onDeselectedAssetsChange(updatedAssets: SpAssetTreeNode[]): void {
        this.deselectedAssets = updatedAssets;
    }

    onOriginalAssetsEmitted(updatedAssets: SpAssetTreeNode[]): void {
        this.originalAssets = updatedAssets;
    }

    onToggleDuplicates(isChecked: boolean): void {
        const transformationConfig =
            this.adapterDescription.transformationConfig;

        if (isChecked) {
            // Restore the cached values if they exist, otherwise set default values
            transformationConfig.removeDuplicateRule = this
                .cachedDuplicateRule ?? {
                filterTimeWindow: '0',
            };
        } else {
            this.cachedDuplicateRule = transformationConfig.removeDuplicateRule;
            delete transformationConfig.removeDuplicateRule;
        }
    }

    onToggleEventRateReduction(isChecked: boolean): void {
        const transformationConfig =
            this.adapterDescription.transformationConfig;

        if (isChecked) {
            // Restore the cached values if they exist, otherwise set default values
            this.adapterDescription.transformationConfig.reduceEventRateRule =
                this.cachedEventRateRule ??
                ReduceEventRateRule.fromData({
                    aggregationTimeWindow: 1000,
                    aggregationType: 'none',
                });
        } else {
            this.cachedEventRateRule = transformationConfig.reduceEventRateRule;
            delete transformationConfig.reduceEventRateRule;
        }
    }

    public cancel() {
        this.cancelEmitter.emit();
    }

    public goBack() {
        this.goBackEmitter.emit();
    }
}
