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

import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import {
    DataSinkInvocation,
    PersistPipeline,
    PipelineElementService,
} from '@streampipes/platform-services';
import { DialogService } from '@streampipes/shared-ui';
import { of, Subject, take } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { PipelineElementConfig } from '../../model/editor.model';
import { OutputSinksComponent } from './output-sinks.component';

describe('Output sinks', () => {
    it('adds, edits and removes a sink through the parent and preserves the owned pipeline ID', () => {
        const closed = new Subject<PipelineElementConfig | undefined>();
        const open = vi.fn(() => ({ afterClosed: () => closed.pipe(take(1)) }));
        const sink = new DataSinkInvocation();
        sink.elementId = 'sink-1';
        sink.name = 'Data Lake';
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                { provide: DialogService, useValue: { open } },
                {
                    provide: PipelineElementService,
                    useValue: { getDataSinks: () => of([sink]) },
                },
            ],
        });
        const fixture = TestBed.createComponent(OutputSinksComponent);
        const parentChanges: PersistPipeline[][] = [];
        fixture.componentInstance.pipelinesChange.subscribe(children => {
            parentChanges.push(children);
            fixture.componentRef.setInput('pipelines', children);
        });
        fixture.componentRef.setInput('prepareSink', () => of(sink));
        fixture.detectChanges();
        const click = (id: string) =>
            fixture.nativeElement.querySelector(`[data-cy="${id}"]`).click();
        expect(fixture.nativeElement.textContent).toContain(
            'No output sinks configured',
        );
        click('add-output-sink');
        closed.next(undefined);
        expect(parentChanges).toHaveLength(0);
        click('add-output-sink');
        closed.next({ payload: sink } as PipelineElementConfig);
        fixture.detectChanges();
        expect(fixture.nativeElement.textContent).toContain('Data Lake');
        parentChanges[0][0]._id = 'owned-pipeline';
        click('edit-output-sink');
        const edited = DataSinkInvocation.fromData(
            sink,
            new DataSinkInvocation(),
        );
        edited.name = 'Edited sink';
        closed.next({ payload: edited } as PipelineElementConfig);
        fixture.detectChanges();
        expect(parentChanges[1][0]._id).toBe('owned-pipeline');
        expect(fixture.nativeElement.textContent).toContain('Edited sink');
        click('remove-output-sink');
        fixture.detectChanges();
        expect(parentChanges[2]).toEqual([]);
        expect(fixture.nativeElement.textContent).toContain(
            'No output sinks configured',
        );
    });
});
