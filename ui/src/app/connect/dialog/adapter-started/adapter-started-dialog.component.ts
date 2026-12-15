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
    AdapterOutputUpdate,
    DataSinkInvocation,
    DatalakeRestService,
    ManagedOutputsService,
    LinkageData,
    Message,
    Permission,
    PermissionsService,
    PipelineUpdateInfo,
    SpAssetTreeNode,
    SpLogMessage,
} from '@streampipes/platform-services';
import { datasetNameProperty } from '../../model/adapter-dataset-sink';
import {
    AssetSaveService,
    DialogRef,
    SpAlertBannerComponent,
} from '@streampipes/shared-ui';

import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { firstValueFrom } from 'rxjs';
import { SpAdapterStartedLoadingComponent } from './adapter-started-loading/adapter-started-loading.component';
import { SpAdapterStartedUpdateMigrationComponent } from './adapter-started-update-migration/adapter-started-update-migration.component';
import { SpAdapterStartedSuccessComponent } from './adapter-started-success/adapter-started-success.component';
import { SpAdapterStartedPreviewComponent } from './adapter-started-preview/adapter-started-preview.component';
import { MatDivider } from '@angular/material/divider';
import { MatButton } from '@angular/material/button';

@Component({
    selector: 'sp-dialog-adapter-started-dialog',
    templateUrl: './adapter-started-dialog.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpAlertBannerComponent,
        SpAdapterStartedLoadingComponent,
        SpAdapterStartedUpdateMigrationComponent,
        SpAdapterStartedSuccessComponent,
        SpAdapterStartedPreviewComponent,
        MatDivider,
        MatButton,
        TranslatePipe,
    ],
})
export class AdapterStartedDialog implements OnInit {
    translateService = inject(TranslateService);
    public dialogRef = inject(DialogRef<AdapterStartedDialog>);
    private adapterService = inject(AdapterService);
    private assetSaveService = inject(AssetSaveService);
    private dataLakeService = inject(DatalakeRestService);
    private permissionsService = inject(PermissionsService);

    outputWarning = '';
    adapterInstalled = false;

    /**
     * AdapterDescription that should be persisted and started
     */
    @Input() adapter: AdapterDescription;
    @Input() outputs?: AdapterOutputUpdate;
    @Input() sinks: DataSinkInvocation[] = [];
    private readonly managedOutputs = inject(ManagedOutputsService);

    /**
     * Assets selectedAsset to link the adapter tp
     */
    @Input() selectedAssets: SpAssetTreeNode[] = [];
    @Input() deselectedAssets: SpAssetTreeNode[] = [];
    @Input() originalAssets: SpAssetTreeNode[] = [];
    @Input() permission?: Permission;
    @Input() addToAssets = true;

    /**
     * When true a user edited an existing AdapterDescription
     */
    @Input() editMode = false;

    /**
     * This option will immediately start the adapter, when false it the adapter is only created and not started
     */
    @Input() startAdapterNow = true;

    /**
     * Starts a previously stopped adapter after it was successfully updated.
     */
    @Input() startAdapterAfterUpdate = false;

    @Input()
    allResourcesAlias = this.translateService.instant('Resources');

    @Output() linkageDataEmitter: EventEmitter<LinkageData[]> =
        new EventEmitter<LinkageData[]>();

    adapterUpdatePreflight = false;
    adapterPipelineUpdateInfos: PipelineUpdateInfo[];
    loading = false;
    loadingText = '';
    showPreview = false;
    adapterInstallationSuccessMessage = '';
    adapterElementId = '';
    adapterErrorMessage: SpLogMessage;
    addToAssetText = '';
    deletedFromAssetText = '';

    ngOnInit() {
        queueMicrotask(() => {
            if (this.editMode) {
                this.initAdapterUpdatePreflight();
            } else {
                this.addAdapter();
            }
        });
    }

    initAdapterUpdatePreflight(): void {
        this.loadingText = this.translateService.instant(
            'Checking migrations for adapter {{adapterName}}',
            {
                adapterName: this.adapter.name,
            },
        );
        this.loading = true;
        this.adapterService
            .performPipelineMigrationPreflight(this.adapter)
            .subscribe(res => {
                if (res.length === 0) {
                    this.updateAdapter();
                } else {
                    this.adapterUpdatePreflight = true;
                    this.adapterPipelineUpdateInfos = res;
                    this.loading = false;
                }
            });
    }

    updateAdapter(): void {
        this.loadingText = this.translateService.instant(
            'Updating adapter {{adapterName}}',
            {
                adapterName: this.adapter.name,
            },
        );

        this.loadingText = this.translateService.instant(
            'Updating adapter {{adapterName}}',
            {
                adapterName: this.adapter.name,
            },
        );

        this.loading = true;
        this.adapterService
            .updateAdapter(this.adapter, this.outputs)
            .subscribe({
                next: async status => {
                    if (status.success) {
                        this.outputWarning =
                            status.notifications?.[0]?.additionalInformation;
                        try {
                            await this.persistManageMetadata();
                            this.finishAdapterUpdate();
                        } catch (error) {
                            this.onAssetSaveFailure(error);
                        }
                    } else {
                        const errorLogMessage = this.getErrorLogMessage(status);

                        this.onAdapterFailure(errorLogMessage);
                    }
                },
                error: error => {
                    this.onAdapterFailure(error.error);
                },
            });
    }

    private finishAdapterUpdate(): void {
        const successMessage = `Adapter ${this.adapter.name} was successfully updated and is available in the pipeline editor.`;

        if (!this.startAdapterAfterUpdate) {
            this.onAdapterReady(successMessage);
            return;
        }

        this.loadingText = this.translateService.instant(
            'Starting adapter {{adapterName}}',
            {
                adapterName: this.adapter.name,
            },
        );
        this.adapterService
            .startAdapterByElementId(this.adapter.elementId)
            .subscribe({
                next: result => {
                    this.outputWarning =
                        result.notifications?.[0]?.additionalInformation;
                    this.onAdapterReady(successMessage);
                },
                error: error => this.onAdapterFailure(error.error),
            });
    }

    addAdapter() {
        this.loadingText = this.translateService.instant(
            'Creating adapter {{adapterName}}',
            {
                adapterName: this.adapter.name,
            },
        );
        this.loadingText = this.translateService.instant(
            'Creating adapter {{adapterName}}',
            {
                adapterName: this.adapter.name,
            },
        );
        this.loading = true;
        this.adapterService
            .addAdapterWithOutputs(this.adapter, this.sinks)
            .subscribe(
                status => {
                    if (status.success) {
                        const adapterElementId = status.notifications[0].title;
                        this.adapterElementId = adapterElementId;
                        this.startAdapter(adapterElementId, true, () =>
                            this.addToAsset(),
                        );
                    } else {
                        const errorMsg: SpLogMessage =
                            this.getErrorLogMessage(status);

                        this.onAdapterFailure(errorMsg);
                    }
                },
                error => {
                    this.onAdapterFailure(error.error);
                },
            );
    }

    private getErrorLogMessage(status: Message): SpLogMessage {
        const notification = status.notifications[0] || {
            title: 'Unknown Error',
            description: '',
        };
        return {
            cause: notification.title,
            detail: '',
            fullStackTrace: notification.description,
            level: 'ERROR',
            title: 'Unknown Error',
        };
    }

    startAdapter(
        adapterElementId: string,
        showPreview = false,
        afterStart?: () => Promise<void>,
    ): void {
        const successMessage = this.translateService.instant(
            'Your new data stream is now available in the pipeline editor.',
        );
        if (this.startAdapterNow) {
            this.adapterElementId = adapterElementId;
            this.loadingText = this.translateService.instant(
                'Starting adapter {{adapterName}}',
                {
                    adapterName: this.adapter.name,
                },
            );
            this.loadingText = this.translateService.instant(
                'Starting adapter {{adapterName}}',
                {
                    adapterName: this.adapter.name,
                },
            );
            this.adapterService
                .startAdapterByElementId(adapterElementId)
                .subscribe({
                    next: result => {
                        this.outputWarning =
                            result.notifications?.[0]?.additionalInformation;
                        void this.finishAdapterStart(
                            successMessage,
                            showPreview,
                            afterStart,
                        );
                    },
                    error: error => {
                        this.onAdapterFailure(error.error);
                    },
                });
        } else {
            void this.finishAdapterStart(successMessage, false, afterStart);
        }
    }

    private async finishAdapterStart(
        successMessage: string,
        showPreview: boolean,
        afterStart?: () => Promise<void>,
    ): Promise<void> {
        try {
            await afterStart?.();
            this.onAdapterReady(successMessage, showPreview);
        } catch (error) {
            this.onAssetSaveFailure(error);
        }
    }

    private onAssetSaveFailure(error: unknown): void {
        this.onAdapterFailure({
            cause: `${error}`,
            detail: '',
            fullStackTrace: `${error}`,
            level: 'ERROR',
            title: 'Could not save asset links',
        });
    }

    onAdapterFailure(adapterErrorMessage: SpLogMessage) {
        this.adapterInstalled = true;

        this.adapterErrorMessage = adapterErrorMessage;

        this.loading = false;
    }

    onAdapterReady(successMessage: string, showPreview = false): void {
        this.adapterInstallationSuccessMessage = successMessage;
        this.adapterInstalled = true;
        this.loading = false;
        if (showPreview) {
            this.showPreview = true;
        }
    }

    onCloseConfirm() {
        this.dialogRef.close('Confirm');
    }

    onKeepEditing() {
        this.dialogRef.close('KeepEditing');
    }

    async addToAsset(): Promise<void> {
        let linkageData: LinkageData[];

        if (!this.editMode) {
            const adapter = await this.getAdapter();
            linkageData = this.createLinkageData(adapter);

            if (this.startAdapterNow && this.selectedAssets.length > 0) {
                await this.addDataLakeLinkageData(adapter, linkageData);
            }
        } else {
            linkageData = this.createLinkageData(this.adapter);
        }

        if (this.addToAssets) {
            await this.saveAssets(linkageData);
        }

        this.setSuccessMessage();
    }

    private async getAdapter(): Promise<AdapterDescription> {
        return await firstValueFrom(
            this.adapterService.getAdapter(this.adapterElementId),
        );
    }

    private createLinkageData(adapter: AdapterDescription): LinkageData[] {
        return [
            {
                type: 'adapter',
                id:
                    this.adapterElementId !== ''
                        ? this.adapterElementId
                        : adapter.elementId,
                name: adapter.name,
            },
            {
                type: 'data-stream',
                id: adapter.correspondingDataStreamElementId,
                name: adapter.name,
            },
        ];
    }

    private async addDataLakeLinkageData(
        adapter: AdapterDescription,
        linkageData: LinkageData[],
    ): Promise<void> {
        const view = await firstValueFrom(
            this.managedOutputs.read(
                this.adapterService.outputsUrl(adapter.elementId),
            ),
        );
        const datasetNames = new Set(
            view.outputs
                .flatMap(output => output.sinks.map(sink => sink.configuration))
                .map(sink => datasetNameProperty(sink)?.value)
                .filter(name => !!name),
        );
        for (const name of datasetNames) {
            const dataset = await firstValueFrom(
                this.dataLakeService.getMeasurementByName(name),
            );
            linkageData.push({ type: 'dataset', id: dataset.elementId, name });
        }
    }

    private async saveAssets(linkageData: LinkageData[]): Promise<void> {
        await this.assetSaveService.saveSelectedAssets(
            this.selectedAssets,
            linkageData,
            this.deselectedAssets,
            this.originalAssets,
        );
    }

    private setSuccessMessage(): void {
        if (this.addToAssets && this.selectedAssets.length > 0) {
            this.addToAssetText = this.translateService.instant(
                'Your Assets were successfully added.',
            );
        }
        if (
            this.addToAssets &&
            this.deselectedAssets &&
            this.deselectedAssets.length > 0
        ) {
            this.deletedFromAssetText = this.translateService.instant(
                'Your Assets were successfully deleted.',
            );
        }
    }

    private async persistManageMetadata(): Promise<void> {
        if (this.permission) {
            await firstValueFrom(
                this.permissionsService.updatePermission(this.permission),
            );
        }

        await this.addToAsset();
    }
}
