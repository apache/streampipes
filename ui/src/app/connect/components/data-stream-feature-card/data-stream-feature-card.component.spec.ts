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
import { Router } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import {
    AdapterService,
    GenericStorageService,
    PipelineElementService,
} from '@streampipes/platform-services';
import { Observable, of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { DataStreamFeatureCardComponent } from './data-stream-feature-card.component';

describe('DataStreamFeatureCardComponent', () => {
    const detailsButton = '[data-cy="feature-card-show-details"]';

    function render(
        stream$: Observable<unknown>,
        adapter$: Observable<unknown> = of(undefined),
    ) {
        const navigate = vi.fn();
        TestBed.configureTestingModule({
            imports: [DataStreamFeatureCardComponent],
            providers: [
                provideTranslateService(),
                { provide: Router, useValue: { navigate } },
                {
                    provide: PipelineElementService,
                    useValue: { getDataStreamByElementId: () => stream$ },
                },
                {
                    provide: AdapterService,
                    useValue: { getAdapter: () => adapter$ },
                },
                {
                    provide: GenericStorageService,
                    useValue: { getAllDocuments: () => of([]) },
                },
            ],
        });
        const fixture = TestBed.createComponent(DataStreamFeatureCardComponent);
        const onClose = vi.fn();
        fixture.componentInstance.resourceId = 'stream-1';
        fixture.componentInstance.onClose = onClose;
        fixture.detectChanges();
        return {
            element: fixture.nativeElement as HTMLElement,
            navigate,
            onClose,
        };
    }

    it('closes and opens the producing adapter from the details', () => {
        const { element, navigate, onClose } = render(
            of({ name: 'Flow', correspondingAdapterId: 'adapter-1' }),
            of({ name: 'PLC' }),
        );

        expect(element.textContent).toContain('PLC');
        element.querySelector<HTMLButtonElement>(detailsButton).click();
        expect(onClose).toHaveBeenCalledOnce();
        expect(navigate).toHaveBeenCalledWith([
            'connect',
            'details',
            'adapter-1',
            'data',
        ]);
    });

    it('offers no details without a readable adapter', () => {
        const { element } = render(
            of({ name: 'Flow', correspondingAdapterId: 'adapter-1' }),
            throwError(() => new Error('403')),
        );

        expect(element.querySelector('h2').textContent.trim()).toBe('Flow');
        expect(element.querySelector(detailsButton)).toBeNull();
    });

    it('shows the error state when the stream cannot be loaded', () => {
        const { element } = render(throwError(() => new Error('404')));

        expect(
            element.querySelector('[data-cy="feature-card-failed"]'),
        ).not.toBeNull();
    });
});
