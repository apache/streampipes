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
    ManagedOutputsService,
    PipelineService,
    PipelineElementService,
} from '@streampipes/platform-services';
import { of } from 'rxjs';
import { expect, it, vi } from 'vitest';
import { ManagedOutputsComponent } from './managed-outputs.component';

it('keeps outputs read-only even with write access and refreshes expanded logs', async () => {
    const read = vi.fn().mockImplementation(() =>
        of({
            revision: 'r1',
            running: true,
            editable: true,
            outputs: [
                {
                    target: { key: 'raw' },
                    sinks: [
                        {
                            id: 'archive',
                            configuration: { name: 'Archive' },
                            running: read.mock.calls.length > 1,
                            healthStatus: 'OK',
                        },
                    ],
                },
            ],
        }),
    );
    const getDataSinks = vi.fn(() => of([]));
    TestBed.configureTestingModule({
        providers: [
            provideTranslateService(),
            { provide: PipelineService, useValue: {} },
            {
                provide: PipelineElementService,
                useValue: { getDataSinks },
            },
            { provide: ManagedOutputsService, useValue: { read } },
        ],
    });
    const fixture = TestBed.createComponent(ManagedOutputsComponent);
    fixture.componentRef.setInput('url', '/owner/outputs');
    const load = vi
        .fn()
        .mockReturnValueOnce(of([{ message: 'first' }]))
        .mockReturnValue(of([{ message: 'second' }]));
    fixture.componentRef.setInput('loadStatus', load);
    fixture.detectChanges();
    const view = fixture.nativeElement;
    expect(view.textContent).toContain('Error');
    expect(load).not.toHaveBeenCalled();
    view.querySelector('[data-cy="sink-logs"]').click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(load).toHaveBeenCalledWith('archive');
    expect(view.textContent).toContain('first');
    fixture.componentInstance.load();
    fixture.detectChanges();
    expect(view.textContent).toContain('second');
    expect(view.textContent).not.toContain('Error');
    expect(getDataSinks).not.toHaveBeenCalled();
    for (const action of ['add', 'edit', 'remove']) {
        expect(
            view.querySelector(`[data-cy="${action}-output-sink"]`),
        ).toBeNull();
    }
});
