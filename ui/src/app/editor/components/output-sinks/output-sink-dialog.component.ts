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
    DestroyRef,
    Input,
    OnInit,
    inject,
} from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatDivider } from '@angular/material/divider';
import { TranslatePipe } from '@ngx-translate/core';
import { DataSinkInvocation } from '@streampipes/platform-services';
import {
    DialogRef,
    FormLabelComponent,
    PipelineElementComponent,
    SpAlertBannerComponent,
} from '@streampipes/shared-ui';
import { Observable } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CustomizeComponent } from '../../dialog/customize/customize.component';
import {
    PipelineElementConfig,
    PipelineElementConfigurationStatus,
} from '../../model/editor.model';

export type PrepareOutputSink = (
    sink: DataSinkInvocation,
    editing: boolean,
) => Observable<DataSinkInvocation>;

@Component({
    changeDetection: ChangeDetectionStrategy.Eager,
    selector: 'sp-output-sink-dialog',
    templateUrl: './output-sink-dialog.component.html',
    styleUrl: './output-sink-dialog.component.scss',
    imports: [
        MatButton,
        MatDivider,
        TranslatePipe,
        PipelineElementComponent,
        SpAlertBannerComponent,
        FormLabelComponent,
        CustomizeComponent,
    ],
})
export class OutputSinkDialogComponent implements OnInit {
    @Input() sinks: DataSinkInvocation[];
    @Input() prepareSink: PrepareOutputSink;
    @Input() existing?: DataSinkInvocation;
    readonly dialog = inject(DialogRef);
    private readonly destroyRef = inject(DestroyRef);
    loading = false;
    error = '';
    selected?: PipelineElementConfig;

    ngOnInit(): void {
        if (this.existing) this.select(this.existing);
    }

    select(sink: DataSinkInvocation): void {
        if (this.loading) return;
        this.loading = true;
        this.error = '';
        const copy = DataSinkInvocation.fromData(
            sink,
            new DataSinkInvocation(),
        );
        this.prepareSink(copy, !!this.existing)
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: prepared => {
                    if (this.existing)
                        prepared.elementId = this.existing.elementId;
                    this.selected = {
                        type: 'action',
                        payload: prepared,
                        settings: {
                            displaySettings: 'connectable-editor',
                            connectable: 'connectable',
                            disabled: false,
                            loadingStatus: false,
                            position: { x: 0, y: 0 },
                            completed: this.existing
                                ? PipelineElementConfigurationStatus.OK
                                : PipelineElementConfigurationStatus.INCOMPLETE,
                        },
                    };
                    this.loading = false;
                },
                error: err => {
                    this.loading = false;
                    this.error =
                        (typeof err.error === 'string' && err.error) ||
                        err.error?.title ||
                        err.error?.message ||
                        err.message;
                },
            });
    }
}
