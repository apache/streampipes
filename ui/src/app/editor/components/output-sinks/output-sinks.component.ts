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
    EventEmitter,
    Input,
    Output,
    inject,
} from '@angular/core';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    DataSinkInvocation,
    PersistPipeline,
    PipelineElementService,
} from '@streampipes/platform-services';
import {
    DialogService,
    FormLabelComponent,
    PanelType,
    SpAlertBannerComponent,
    SpBasicInnerPanelComponent,
} from '@streampipes/shared-ui';
import {
    OutputSinkDialogComponent,
    PrepareOutputSink,
} from './output-sink-dialog.component';
import { PipelineElementConfig } from '../../model/editor.model';

@Component({
    changeDetection: ChangeDetectionStrategy.Eager,
    selector: 'sp-output-sinks',
    templateUrl: './output-sinks.component.html',
    styleUrl: './output-sinks.component.scss',
    imports: [
        MatButton,
        MatIconButton,
        MatIcon,
        TranslatePipe,
        SpBasicInnerPanelComponent,
        SpAlertBannerComponent,
        FormLabelComponent,
    ],
})
export class OutputSinksComponent {
    @Input() pipelines: PersistPipeline[] = [];
    @Input({ required: true }) prepareSink: PrepareOutputSink;
    @Output() pipelinesChange = new EventEmitter<PersistPipeline[]>();

    private readonly dialogs = inject(DialogService);
    private readonly translate = inject(TranslateService);
    sinks: DataSinkInvocation[] = [];

    constructor() {
        inject(PipelineElementService)
            .getDataSinks()
            .subscribe(sinks => {
                this.sinks = [...sinks].sort((a, b) =>
                    a.name.localeCompare(b.name),
                );
            });
    }

    configure(child?: PersistPipeline): void {
        const dialog = this.dialogs.open(OutputSinkDialogComponent, {
            panelType: PanelType.SLIDE_IN_PANEL,
            title: child
                ? this.translate.instant('Configure Output Sink')
                : this.translate.instant('Add Output Sink'),
            width: '50vw',
            data: {
                sinks: this.sinks,
                prepareSink: this.prepareSink,
                existing: child?.actions[0],
            },
        });
        dialog.afterClosed().subscribe((result?: PipelineElementConfig) => {
            if (!result) return;
            const updated =
                PersistPipeline.fromData(child) ?? new PersistPipeline();
            updated.actions = [result.payload as DataSinkInvocation];
            this.pipelinesChange.emit(
                child
                    ? this.pipelines.map(p => (p === child ? updated : p))
                    : [...this.pipelines, updated],
            );
        });
    }

    remove(child: PersistPipeline): void {
        this.pipelinesChange.emit(this.pipelines.filter(p => p !== child));
    }
}
