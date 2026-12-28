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
    DestroyRef,
    EventEmitter,
    Input,
    OnInit,
    Output,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
    ExtensionInstallationService,
    ExtensionItemDescription,
    ExtensionItemInstallationRequest,
} from '@streampipes/platform-services';
import { AppConstants } from '../../../services/app.constants';
import {
    DialogService,
    ObjectManageDialogComponent,
    ObjectManageDialogResourceConfig,
    PanelType,
    SpLabelComponent,
    SpOverviewCardComponent,
    SpStatusLabelComponent,
} from '@streampipes/shared-ui';
import { ExtensionsInstallationService } from '../extensions-installation.service';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { MatIcon } from '@angular/material/icon';

@Component({
    selector: 'sp-endpoint-item',
    templateUrl: './endpoint-item.component.html',
    styleUrls: ['./endpoint-item.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpOverviewCardComponent,
        SpLabelComponent,
        SpStatusLabelComponent,
        MatCheckbox,
        MatIconButton,
        MatButton,
        MatMenuTrigger,
        MatMenu,
        MatMenuItem,
        MatIcon,
        TranslatePipe,
    ],
})
export class EndpointItemComponent implements OnInit {
    private snackBar = inject(MatSnackBar);
    private extensionInstallationService = inject(ExtensionInstallationService);
    private addService = inject(ExtensionsInstallationService);
    private destroyRef = inject(DestroyRef);
    appConstants = inject(AppConstants);
    private dialogService = inject(DialogService);
    private translateService = inject(TranslateService);

    @Input()
    item: ExtensionItemDescription;

    itemTypeTitle: string;
    itemTypeColor: string;

    @Input()
    itemSelected: boolean;

    image?: string;

    @Output()
    selectionChange = new EventEmitter<void>();

    @Output()
    triggerInstallation = new EventEmitter<{
        endpointItems: ExtensionItemDescription[];
        install: boolean;
    }>();

    ngOnInit(): void {
        this.findItemTypeTitle();
        this.findItemColor();
        if (this.item.includesIcon) {
            this.addService
                .getExtensionItemIcon(this.item)
                .pipe(takeUntilDestroyed(this.destroyRef))
                .subscribe({
                    next: blob => {
                        const url = URL.createObjectURL(blob);
                        this.image = url;
                        this.destroyRef.onDestroy(() =>
                            URL.revokeObjectURL(url),
                        );
                    },
                    error: () => (this.image = undefined),
                });
        }
    }

    findItemTypeTitle() {
        if (this.item.serviceTagPrefix === 'ADAPTER') {
            this.itemTypeTitle = this.translateService.instant('Adapter');
        } else if (this.item.serviceTagPrefix === 'DATA_STREAM') {
            this.itemTypeTitle = this.translateService.instant('Data Stream');
        } else if (this.item.serviceTagPrefix === 'DATA_PROCESSOR') {
            this.itemTypeTitle =
                this.translateService.instant('Data Processor');
        } else {
            this.itemTypeTitle = this.translateService.instant('Data Sink');
        }
    }

    findItemColor() {
        if (this.item.serviceTagPrefix === 'ADAPTER') {
            this.itemTypeColor = 'var(--color-adapter)';
        } else if (this.item.serviceTagPrefix === 'DATA_STREAM') {
            this.itemTypeColor = 'var(--color-data-source)';
        } else if (this.item.serviceTagPrefix === 'DATA_PROCESSOR') {
            this.itemTypeColor = 'var(--color-processor)';
        } else {
            this.itemTypeColor = 'var(--color-sink)';
        }
    }

    toggleInstallation(event: Event) {
        event.stopPropagation();
        this.triggerInstallation.emit({
            endpointItems: [this.item],
            install: !this.item.installed,
        });
    }

    refresh(extensionItem: ExtensionItemDescription) {
        const installationReq: ExtensionItemInstallationRequest = {
            serviceTagPrefix: extensionItem.serviceTagPrefix,
            publicElement: false,
            appId: extensionItem.appId,
        };
        this.extensionInstallationService
            .update(installationReq)
            .subscribe(msg => {
                this.snackBar.open(msg.notifications[0].title, 'Ok', {
                    duration: 2000,
                });
            });
    }

    showPermissionsDialog(elementId: string, elementName: string) {
        this.dialogService.open(ObjectManageDialogComponent, {
            panelType: PanelType.SLIDE_IN_PANEL,
            title: this.translateService.instant('Manage'),
            width: '50vw',
            data: {
                objectInstanceId: elementId,
                resource: {
                    elementId,
                    name: elementName,
                },
                saveMode: 'immediate',
                resourceConfig: {
                    resourceLabel: 'Pipeline element',
                    nameLabel: 'Pipeline element name',
                    nameProperty: 'name',
                    showResourceFields: false,
                    showAssetLinking: false,
                } as ObjectManageDialogResourceConfig,
                headerTitle: this.translateService.instant(
                    'Manage Pipeline Element {{name}}',
                    { name: elementName },
                ),
            },
        });
    }
}
