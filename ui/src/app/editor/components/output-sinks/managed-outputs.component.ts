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
    EventEmitter,
    Input,
    OnInit,
    Output,
    inject,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import {
    ManagedOutputs,
    ManagedOutputsService,
    PipelineStatusMessage,
} from '@streampipes/platform-services';
import {
    SpAlertBannerComponent,
    SpSpinnerComponent,
} from '@streampipes/shared-ui';
import { Observable, finalize } from 'rxjs';
import { OutputSinksComponent } from './output-sinks.component';

@Component({
    selector: 'sp-managed-outputs',
    templateUrl: './managed-outputs.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        OutputSinksComponent,
        MatIconButton,
        MatIcon,
        TranslatePipe,
        SpAlertBannerComponent,
        SpSpinnerComponent,
    ],
})
export class ManagedOutputsComponent implements OnInit {
    @Input({ required: true }) url: string;
    @Input({ required: true }) loadStatus: (
        id: string,
    ) => Observable<PipelineStatusMessage[]>;
    @Output() refreshed = new EventEmitter<void>();
    private readonly api = inject(ManagedOutputsService);
    private readonly destroyRef = inject(DestroyRef);
    view?: ManagedOutputs;
    busy = false;
    error = '';

    ngOnInit(): void {
        this.load();
    }

    load(): void {
        if (this.busy) return;
        this.busy = true;
        this.error = '';
        this.api
            .read(this.url)
            .pipe(
                takeUntilDestroyed(this.destroyRef),
                finalize(() => (this.busy = false)),
            )
            .subscribe({
                next: view => {
                    if (this.view) this.refreshed.emit();
                    this.view = view;
                },
                error: err => {
                    this.error =
                        err.error?.message ||
                        err.error?.detail ||
                        err.error?.title ||
                        err.message;
                },
            });
    }
}
