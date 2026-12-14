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
    inject,
    Input,
    OnInit,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    DataProcessorInvocation,
    DataSinkInvocation,
    EventGrounding,
    SpDataStream,
} from '@streampipes/platform-services';
import { DialogRef } from '@streampipes/shared-ui';
import { PipelineElementUnion } from '../../editor/model/editor.model';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { MatTab, MatTabGroup } from '@angular/material/tabs';
import {
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatHeaderRow,
    MatHeaderRowDef,
    MatRow,
    MatRowDef,
    MatTable,
} from '@angular/material/table';
import { MatButton, MatIconButton } from '@angular/material/button';
import { CdkCopyToClipboard } from '@angular/cdk/clipboard';
import { MatTooltip } from '@angular/material/tooltip';
import { MatIcon } from '@angular/material/icon';
import { MatDivider } from '@angular/material/divider';

@Component({
    selector: 'sp-pipeline-element-topics',
    templateUrl: './topics.component.html',
    styleUrls: ['./topics.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatTabGroup,
        MatTab,
        MatTable,
        MatColumnDef,
        MatHeaderCellDef,
        MatHeaderCell,
        MatCellDef,
        MatCell,
        MatIconButton,
        CdkCopyToClipboard,
        MatTooltip,
        MatIcon,
        MatHeaderRowDef,
        MatHeaderRow,
        MatRowDef,
        MatRow,
        MatDivider,
        MatButton,
        TranslatePipe,
    ],
})
export class TopicsComponent implements OnInit {
    private dialogRef = inject<DialogRef<TopicsComponent>>(DialogRef);

    translateService = inject(TranslateService);
    selectedTabIndex = 0;

    availableTabs = [
        this.translateService.instant('Topics'),
        this.translateService.instant('Code'),
    ];

    tabs: string[] = [];

    @Input()
    pipelineElement: PipelineElementUnion;
    isDataStream: boolean;

    // Stable rows per grounding, so that the tables do not re-render on every check.
    private groundingRows = new WeakMap<EventGrounding, EventGrounding[]>();

    ngOnInit() {
        if (
            this.pipelineElement instanceof SpDataStream ||
            this.pipelineElement instanceof DataProcessorInvocation ||
            this.pipelineElement instanceof DataSinkInvocation
        ) {
            this.tabs = this.availableTabs;
        } else {
            this.tabs = [this.availableTabs[1]];
            this.selectedTabIndex = 1;
        }
    }

    isSpDataStream(element: PipelineElementUnion): element is SpDataStream {
        return element instanceof SpDataStream;
    }

    isDataProcessorInvocation(
        element: PipelineElementUnion,
    ): element is DataProcessorInvocation {
        return element instanceof DataProcessorInvocation;
    }

    isDataSinkInvocation(
        element: PipelineElementUnion,
    ): element is DataSinkInvocation {
        return element instanceof DataSinkInvocation;
    }

    close() {
        setTimeout(() => {
            this.dialogRef.close();
        });
    }

    protected readonly SpDataStream = SpDataStream;

    groundingsOf(
        stream: { eventGrounding?: EventGrounding } | undefined,
    ): EventGrounding[] {
        const grounding = stream?.eventGrounding;
        if (!grounding) {
            return [];
        }
        if (!this.groundingRows.has(grounding)) {
            this.groundingRows.set(grounding, [grounding]);
        }
        return this.groundingRows.get(grounding);
    }
}
