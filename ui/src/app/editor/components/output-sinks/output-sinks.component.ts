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
    OnInit,
    Output,
    inject,
} from '@angular/core';
import { Observable } from 'rxjs';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    DataSinkInvocation,
    OutputSink,
    PipelineElementService,
} from '@streampipes/platform-services';
import {
    DialogService,
    FormLabelComponent,
    PanelType,
    SpAlertBannerComponent,
    SpBasicInnerPanelComponent,
    SpLabelComponent,
} from '@streampipes/shared-ui';
import {
    OutputSinkDialogComponent,
    PrepareOutputSink,
} from './output-sink-dialog.component';
import { PipelineStatusComponent } from '../../../pipeline-details/components/pipeline-details-expansion-panel/status/pipeline-status.component';
import { PipelineElementConfig } from '../../model/editor.model';

@Component({
    changeDetection: ChangeDetectionStrategy.Eager,
    selector: 'sp-output-sinks',
    templateUrl: './output-sinks.component.html',
    styleUrl: './output-sinks.component.scss',
    imports: [
        SpLabelComponent,
        PipelineStatusComponent,
        MatButton,
        MatIconButton,
        MatIcon,
        TranslatePipe,
        SpBasicInnerPanelComponent,
        SpAlertBannerComponent,
        FormLabelComponent,
    ],
})
export class OutputSinksComponent implements OnInit {
    @Input() sinkCatalog?: Observable<DataSinkInvocation[]>;
    @Input() items: OutputSink[] = [];
    @Input() title?: string;
    @Input() shared = false;
    @Input() runtime?: {
        running: boolean;
        loadStatus: PipelineStatusComponent['loadStatus'];
    };
    expanded?: string;
    @Input() prepareSink?: PrepareOutputSink;
    @Output() itemsChange = new EventEmitter<OutputSink[]>();

    private readonly dialogs = inject(DialogService);
    private readonly translate = inject(TranslateService);
    sinks: DataSinkInvocation[] = [];

    private readonly pipelineElements = inject(PipelineElementService);

    ngOnInit(): void {
        if (!this.prepareSink) return;
        (this.sinkCatalog ?? this.pipelineElements.getDataSinks()).subscribe(
            sinks => {
                this.sinks = [...sinks].sort((a, b) =>
                    a.name.localeCompare(b.name),
                );
            },
        );
    }

    configure(child?: OutputSink): void {
        if (!this.prepareSink || this.shared) return;
        const dialog = this.dialogs.open(OutputSinkDialogComponent, {
            panelType: PanelType.SLIDE_IN_PANEL,
            title: child
                ? this.translate.instant('Configure Output Sink')
                : this.translate.instant('Add Output Sink'),
            width: '50vw',
            data: {
                sinks: this.sinks,
                prepareSink: this.prepareSink,
                existing: child?.configuration,
            },
        });
        dialog.afterClosed().subscribe((result?: PipelineElementConfig) => {
            if (!result) return;
            const configuration = result.payload as DataSinkInvocation;
            this.itemsChange.emit(
                child
                    ? this.items.map(item =>
                          item === child ? { ...child, configuration } : item,
                      )
                    : [...this.items, { configuration }],
            );
        });
    }

    remove(item: OutputSink): void {
        if (!this.prepareSink) return;
        this.itemsChange.emit(this.items.filter(sink => sink !== item));
    }
}
