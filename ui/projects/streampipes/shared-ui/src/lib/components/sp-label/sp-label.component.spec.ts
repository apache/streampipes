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
import { SpColorizationService } from '../../services/colorization.service';

describe('SpLabelComponent solid contrast', () => {
    it('uses the current tone with the existing contrast as fallback', () => {
        const fixture = TestBed.createComponent(SpLabelComponent);
        const colors = TestBed.inject(SpColorizationService);
        fixture.componentRef.setInput('variant', 'solid');
        for (const tone of ['success', 'warning']) {
            fixture.componentRef.setInput('tone', tone);
            fixture.detectChanges();
            const fallback = colors.generateContrastColor(
                `var(--color-${tone})`,
            );
            expect(fixture.componentInstance.hostContrast).toBe(
                `var(--color-on-${tone}, ${fallback})`,
            );
        }
    });

    it('keeps explicit colors independent of semantic tones', () => {
        const fixture = TestBed.createComponent(SpLabelComponent);
        fixture.componentRef.setInput('variant', 'solid');
        fixture.componentRef.setInput('tone', 'warning');
        fixture.componentRef.setInput('color', '#445566');
        fixture.detectChanges();
        expect(fixture.componentInstance.hostContrast).toBe(
            TestBed.inject(SpColorizationService).generateContrastColor(
                '#445566',
            ),
        );
    });
});
