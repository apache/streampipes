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

import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { beforeEach, describe, expect, it } from 'vitest';
import { SpBasicInnerPanelComponent } from './basic-inner-panel.component';

@Component({
    imports: [SpBasicInnerPanelComponent],
    template: `
        <sp-basic-inner-panel
            id="form"
            panelTitle="Basic settings"
            description="How the adapter reads data"
        >
            <button header id="docs">Docs</button>
            <p id="content">Content</p>
        </sp-basic-inner-panel>
        <sp-basic-inner-panel
            id="flush"
            panelTitle="Preview"
            padding="none"
            [level]="3"
        >
            <pre>preview</pre>
        </sp-basic-inner-panel>
        <sp-basic-inner-panel
            id="comparison"
            [hideToolbar]="true"
            padding="none"
        >
            <pre>comparison</pre>
        </sp-basic-inner-panel>
        <sp-basic-inner-panel id="legacy" panelTitle="Fields" innerPadding="0">
            <p>Rows</p>
        </sp-basic-inner-panel>
        <sp-basic-inner-panel
            id="collapsible"
            panelTitle="Details"
            [collapsible]="true"
            [(collapsed)]="collapsed"
        >
            <p>Details</p>
        </sp-basic-inner-panel>
    `,
})
class InnerPanelHostComponent {
    readonly collapsed = signal(false);
}

describe('SpBasicInnerPanelComponent', () => {
    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService()],
        });
    });

    function render() {
        const fixture = TestBed.createComponent(InnerPanelHostComponent);
        fixture.detectChanges();
        return fixture;
    }

    it('renders the title as a heading with its description and slots', () => {
        const panel = render().nativeElement.querySelector('#form');

        expect(panel.querySelector('[role="heading"]').textContent.trim()).toBe(
            'Basic settings',
        );
        expect(
            panel
                .querySelector('.header-title__description')
                .textContent.trim(),
        ).toBe('How the adapter reads data');
        expect(
            panel.querySelector('.inner-panel-header-actions #docs'),
        ).not.toBe(null);
        expect(panel.querySelector('.inner-panel-body #content')).not.toBe(
            null,
        );
    });

    it('titles page-level panels at level 2 and nested ones at level 3', () => {
        const host = render().nativeElement;

        expect(
            host
                .querySelector('#form .header-title')
                .classList.contains('header-title--level-2'),
        ).toBe(true);
        expect(
            host
                .querySelector('#flush .header-title')
                .classList.contains('header-title--level-3'),
        ).toBe(true);
    });

    it('divides the header only from compact or flush bodies', () => {
        const host = render().nativeElement;

        expect(
            host
                .querySelector('#form .inner-panel')
                .classList.contains('inner-panel-divided'),
        ).toBe(false);
        expect(
            host
                .querySelector('#flush .inner-panel')
                .classList.contains('inner-panel-divided'),
        ).toBe(true);
        expect(
            host
                .querySelector('#flush .inner-panel-body')
                .classList.contains('inner-panel-body--none'),
        ).toBe(true);
    });

    it('keeps edge-to-edge content flush when the toolbar is hidden', () => {
        const panel = render().nativeElement.querySelector('#comparison');
        expect(panel.querySelector('.inner-panel-header')).toBeNull();
        const body = panel.querySelector('.inner-panel-body');
        expect(getComputedStyle(body).paddingTop).toBe('0px');
    });

    it('keeps the deprecated innerPadding as an override', () => {
        const host = render().nativeElement;
        const body = host.querySelector(
            '#legacy .inner-panel-body',
        ) as HTMLElement;

        expect(body.style.padding).toBe('0px');
        expect(
            host
                .querySelector('#legacy .inner-panel')
                .classList.contains('inner-panel-divided'),
        ).toBe(true);
    });

    it('toggles the body and reports the state through collapsed', () => {
        const fixture = render();
        const panel = fixture.nativeElement.querySelector('#collapsible');
        const button = panel.querySelector('.collapse-btn') as HTMLElement;
        const body = panel.querySelector('.inner-panel-body-wrapper');

        expect(button.getAttribute('aria-expanded')).toBe('true');
        expect(body.hasAttribute('inert')).toBe(false);

        button.click();
        fixture.detectChanges();

        expect(fixture.componentInstance.collapsed()).toBe(true);
        expect(button.getAttribute('aria-expanded')).toBe('false');
        expect(body.hasAttribute('inert')).toBe(true);
        expect(
            panel
                .querySelector('.inner-panel')
                .classList.contains('inner-panel-collapsed'),
        ).toBe(true);
    });
});
