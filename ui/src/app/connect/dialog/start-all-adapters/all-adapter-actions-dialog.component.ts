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
import { DialogRef } from '@streampipes/shared-ui';
import {
    AdapterDescription,
    AdapterSummaryDto,
    AdapterService,
} from '@streampipes/platform-services';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { MatDivider } from '@angular/material/divider';
import { MatButton } from '@angular/material/button';

@Component({
    selector: 'sp-start-all-adapters-dialog',
    templateUrl: './all-adapter-actions-dialog.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatDivider, MatButton, TranslatePipe],
})
export class AllAdapterActionsComponent implements OnInit {
    private dialogRef =
        inject<DialogRef<AllAdapterActionsComponent>>(DialogRef);
    private adapterService = inject(AdapterService);
    private translate = inject(TranslateService);

    @Input()
    adapters: Array<AdapterDescription | AdapterSummaryDto>;

    adaptersToModify: Array<AdapterDescription | AdapterSummaryDto>;
    actionStatus: any;
    actionFinished: boolean;
    page: string;
    nextButton: string;
    actionRunning: boolean;

    @Input()
    action: boolean;

    @Input() forceStop = false;

    constructor() {
        this.adaptersToModify = [];
        this.actionStatus = [];
        this.actionFinished = false;
        this.page = 'preview';
        this.nextButton = this.translate.instant('Next');
        this.actionRunning = false;
    }

    ngOnInit() {
        this.getAdaptersToModify();
        if (this.adaptersToModify.length === 0) {
            this.nextButton = this.translate.instant('Close');
            this.page = 'running';
        }
    }

    close(refreshAdapters: boolean) {
        this.dialogRef.close(refreshAdapters);
    }

    next() {
        if (this.page === 'running') {
            this.close(true);
        } else {
            this.page = 'running';
            this.initiateAction(this.adaptersToModify[0], 0);
        }
    }

    getAdaptersToModify() {
        this.adapters.forEach(adapter => {
            if (this.forceStop || adapter.running !== this.action) {
                this.adaptersToModify.push(adapter);
            }
        });
    }

    initiateAction(adapter: AdapterDescription | AdapterSummaryDto, index) {
        this.actionRunning = true;
        this.actionStatus.push({
            name: adapter.name,
            id: index,
            status: this.translate.instant('waiting'),
        });
        this.runAdapterAction(adapter, index);
    }

    runAdapterAction(adapter: AdapterDescription | AdapterSummaryDto, index) {
        const observable = this.action
            ? this.adapterService.startAdapterByElementId(adapter.elementId)
            : this.adapterService.stopAdapterByElementId(
                  adapter.elementId,
                  this.forceStop,
              );
        observable
            .subscribe(data => {
                const warning = data.notifications?.[0]?.additionalInformation;
                this.actionStatus[index].status = warning
                    ? this.translate.instant('Warning') + ' — ' + warning
                    : data.success
                      ? this.translate.instant('success')
                      : this.translate.instant('error');
            })
            .add(() => {
                if (index < this.adaptersToModify.length - 1) {
                    index++;
                    this.initiateAction(this.adaptersToModify[index], index);
                } else {
                    this.nextButton = this.translate.instant('Close');
                    this.actionRunning = false;
                }
            });
    }
}
