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
import { provideRouter, Router } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import {
    CurrentUserService,
    KeyboardShortcutService,
} from '@streampipes/shared-ui';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { ProfileService } from '../../../profile/profile.service';
import { AuthService } from '../../../services/auth.service';
import { AppConstants } from '../../../services/app.constants';
import { CollapseService } from '../../collapse.service';
import { NavMenuService } from '../../navigation/nav-menu.service';
import { IconbarComponent } from './iconbar.component';

@Component({ template: '' })
class TestPageComponent {}

describe('IconbarComponent', () => {
    function setup() {
        const isCollapsed = signal(false);
        const shortcutHintsVisible = signal(false);
        TestBed.configureTestingModule({
            providers: [
                provideRouter([
                    { path: 'old', redirectTo: 'reports', pathMatch: 'full' },
                    { path: 'reports', component: TestPageComponent },
                    { path: 'assets/:id', component: TestPageComponent },
                    {
                        path: 'restricted',
                        component: TestPageComponent,
                        canActivate: [() => false],
                    },
                ]),
                provideTranslateService(),
                {
                    provide: NavMenuService,
                    useValue: {
                        items: ['home', 'assets', 'reports', 'restricted'].map(
                            link => ({
                                link,
                                title: link,
                                category: link === 'home' ? 'top' : 'test',
                                shortcutKey: link[0],
                            }),
                        ),
                    },
                },
                { provide: AppConstants, useValue: { APP_NAME: 'Test' } },
                {
                    provide: CurrentUserService,
                    useValue: { user$: of(undefined) },
                },
                {
                    provide: AuthService,
                    useValue: { isAnyAccessGranted: () => true },
                },
                { provide: ProfileService, useValue: {} },
                { provide: CollapseService, useValue: { isCollapsed } },
                {
                    provide: KeyboardShortcutService,
                    useValue: { shortcutHintsVisible },
                },
            ],
        });
        const fixture = TestBed.createComponent(IconbarComponent);
        fixture.componentInstance.categories = [
            { id: 'top', title: 'top', collapsed: false },
            { id: 'test', title: 'Test', collapsed: false },
        ];
        const host = fixture.nativeElement as HTMLElement;
        return {
            fixture,
            host,
            router: TestBed.inject(Router),
            isCollapsed,
            shortcutHintsVisible,
        };
    }

    it('hides closed groups from keyboard navigation, keeping shortcuts and the icon rail available', () => {
        const { fixture, host, isCollapsed, shortcutHintsVisible } = setup();
        fixture.detectChanges();
        const title =
            host.querySelector<HTMLButtonElement>('.menu-group-title');
        const items = host.querySelector<HTMLElement>('.menu-group-items');
        title.click();
        fixture.detectChanges();
        expect(items.hidden).toBe(true);
        expect(title.getAttribute('aria-expanded')).toBe('false');
        shortcutHintsVisible.set(true);
        fixture.detectChanges();
        expect(items.hidden).toBe(false);
        expect(title.getAttribute('aria-expanded')).toBe('true');
        shortcutHintsVisible.set(false);
        isCollapsed.set(true);
        fixture.detectChanges();
        expect(items.hidden).toBe(false);
    });

    it('keeps top and grouped destinations named while showing collapsed shortcuts', () => {
        const { fixture, host, isCollapsed, shortcutHintsVisible } = setup();
        isCollapsed.set(true);
        shortcutHintsVisible.set(true);
        fixture.detectChanges();

        for (const [link, key] of [
            ['home', 'H'],
            ['assets', 'A'],
        ]) {
            const button = host.querySelector<HTMLButtonElement>(
                `[data-cy="navigation-icon-${link}"]`,
            );
            expect(button.getAttribute('aria-label')).toBe(link);
            expect(button.getAttribute('aria-keyshortcuts')).toBe(
                `Shift+${key}`,
            );
            expect(button.querySelector('kbd').textContent.trim()).toBe(key);
        }
    });

    it('follows the resolved route on initial load, redirects and cancelled navigation', async () => {
        const { fixture, host, router } = setup();
        const selected = () =>
            host
                .querySelector('[aria-current="page"]')
                ?.getAttribute('data-cy');
        await router.navigateByUrl('/assets/42?tab=settings');
        fixture.detectChanges();
        expect(selected()).toBe('navigation-icon-assets');
        await router.navigateByUrl('/old?filter=active');
        fixture.detectChanges();
        expect(selected()).toBe('navigation-icon-reports');
        host.querySelector<HTMLButtonElement>(
            '[data-cy="navigation-icon-restricted"]',
        ).click();
        await fixture.whenStable();
        fixture.detectChanges();
        expect(selected()).toBe('navigation-icon-reports');
    });
});
