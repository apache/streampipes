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

import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { SpBasicHeaderTitleComponent } from './header-title.component';

@Component({
    imports: [SpBasicHeaderTitleComponent],
    template: `
        <sp-basic-header-title-component
            id="section"
            title="General"
            description="Basic application settings"
            [level]="2"
        />
        <sp-basic-header-title-component
            id="dense"
            title="Retention"
            [level]="3"
            margin="0"
        />
    `,
})
class HeaderTitleHostComponent {}

describe('SpBasicHeaderTitleComponent', () => {
    function render(): HTMLElement {
        const fixture = TestBed.createComponent(HeaderTitleHostComponent);
        fixture.detectChanges();
        return fixture.nativeElement;
    }

    it('renders the title as a section heading with its description', () => {
        const title = render().querySelector('#section .header-title');
        const heading = title.querySelector('[role="heading"]');

        expect(title.classList.contains('header-title--level-2')).toBe(true);
        expect(heading.textContent.trim()).toBe('General');
        expect(heading.getAttribute('aria-level')).toBe('2');
        expect(
            title
                .querySelector('.header-title__description')
                .textContent.trim(),
        ).toBe('Basic application settings');
    });

    it('maps level 3 to a sub-heading and honours an explicit margin', () => {
        const title = render().querySelector(
            '#dense .header-title',
        ) as HTMLElement;

        expect(
            title.querySelector('[role="heading"]').getAttribute('aria-level'),
        ).toBe('3');
        expect(title.style.margin).toBe('0px');
        expect(title.querySelector('.header-title__description')).toBe(null);
    });
});
