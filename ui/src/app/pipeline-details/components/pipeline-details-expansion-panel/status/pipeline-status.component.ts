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
    OnChanges,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    Pipeline,
    OutputSink,
    PipelineService,
    PipelineStatusMessage,
} from '@streampipes/platform-services';
import { Observable, map } from 'rxjs';
import { AsyncPipe, DatePipe } from '@angular/common';
import { TranslatePipe } from '@ngx-translate/core';

@Component({
    selector: 'sp-pipeline-status',
    templateUrl: './pipeline-status.component.html',
    styleUrls: ['./pipeline-status.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [AsyncPipe, DatePipe, TranslatePipe],
})
export class PipelineStatusComponent implements OnChanges {
    private pipelineService = inject(PipelineService);

    pipelineStatus$: Observable<PipelineStatusMessage[]>;

    @Input()
    pipeline: Pipeline | OutputSink;

    @Input()
    loadStatus?: (id: string) => Observable<PipelineStatusMessage[]>;

    ngOnChanges(): void {
        const id =
            '_id' in this.pipeline ? this.pipeline._id : this.pipeline.id;
        const status = this.loadStatus
            ? this.loadStatus(id)
            : this.pipelineService.getPipelineStatusById(id);
        this.pipelineStatus$ = status.pipe(
            map(messages =>
                [...messages].sort((a, b) => a.timestamp - b.timestamp),
            ),
        );
    }
}
