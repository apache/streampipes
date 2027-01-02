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
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { FeatureCardHeaderComponent } from './feature-card-header.component';

describe('FeatureCardHeaderComponent', () => {
    beforeEach(() => {
        TestBed.configureTestingModule({
            imports: [FeatureCardHeaderComponent],
            providers: [provideTranslateService()],
        });
    });

    function render(inputs: Partial<FeatureCardHeaderComponent>) {
        const fixture = TestBed.createComponent(FeatureCardHeaderComponent);
        Object.assign(fixture.componentInstance, inputs);
        fixture.detectChanges();
        return {
            header: fixture.componentInstance,
            element: fixture.nativeElement as HTMLElement,
        };
    }

    it('renders the title and omits an empty description', () => {
        const { element } = render({ title: 'Pump', description: '' });

        expect(element.querySelector('h2').textContent.trim()).toBe('Pump');
        expect(element.querySelector('p')).toBeNull();
    });

    it('offers the details only when a link exists', () => {
        const selector = '[data-cy="feature-card-show-details"]';

        expect(
            render({ title: 'Pump' }).element.querySelector(selector),
        ).toBeNull();

        const { header, element } = render({
            title: 'Pump',
            detailsLink: ['pipelines'],
        });
        const onDetails = vi.fn();
        header.detailsClick.subscribe(onDetails);
        element.querySelector<HTMLButtonElement>(selector).click();
        expect(onDetails).toHaveBeenCalledOnce();
    });
});
