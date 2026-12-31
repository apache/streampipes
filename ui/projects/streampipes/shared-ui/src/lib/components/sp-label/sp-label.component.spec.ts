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
import { describe, expect, it } from 'vitest';
import { SpLabelComponent } from './sp-label.component';

describe('SpLabelComponent', () => {
    it('displays zero and defaults to the neutral tone', () => {
        const fixture = TestBed.createComponent(SpLabelComponent);
        fixture.componentRef.setInput('labelText', 0);
        fixture.detectChanges();
        const host = fixture.nativeElement as HTMLElement;
        expect(host.textContent.trim()).toBe('0');
        expect(host.dataset.tone).toBe('neutral');
    });

    it('restores the latest semantic tone when a custom color is removed', () => {
        const fixture = TestBed.createComponent(SpLabelComponent);
        const host = fixture.nativeElement as HTMLElement;
        const color = () => host.style.getPropertyValue('--sp-label-color');
        fixture.componentRef.setInput('tone', 'warning');
        fixture.componentRef.setInput('color', '#445566');
        fixture.detectChanges();
        expect(color()).toBe('#445566');
        expect(host.dataset.tone).toBeUndefined();
        fixture.componentRef.setInput('tone', 'info');
        fixture.componentRef.setInput('color', undefined);
        fixture.detectChanges();
        expect(color()).toBe('var(--color-info)');
        expect(host.dataset.tone).toBe('info');
    });
});
