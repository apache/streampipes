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
import { provideRouter, Router } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { CurrentUserService } from '@streampipes/shared-ui';
import { BehaviorSubject, of, Subject } from 'rxjs';
import { ProfileService } from '../../../profile/profile.service';
import { describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../../services/auth.service';
import { AccountMenuComponent } from './account-menu.component';

describe('AccountMenuComponent', () => {
    function setup(
        collapsed: boolean,
        getUserProfile = vi.fn().mockReturnValue(of({ darkMode: false })),
    ) {
        const darkMode$ = new BehaviorSubject(false);
        const logout = vi.fn();
        const profileSaved$ = new Subject<{
            username: string;
            fullName: string;
        }>();
        const user$ = new BehaviorSubject({
            displayName: 'Mara Weber',
            username: 'mara.weber@example.org',
        });
        TestBed.configureTestingModule({
            providers: [
                provideRouter([]),
                provideTranslateService(),
                { provide: CurrentUserService, useValue: { user$, darkMode$ } },
                {
                    provide: ProfileService,
                    useValue: { getUserProfile, profileSaved$ },
                },
                { provide: AuthService, useValue: { logout } },
            ],
        });
        const fixture = TestBed.createComponent(AccountMenuComponent);
        fixture.componentRef.setInput('collapsed', collapsed);
        fixture.detectChanges();
        const trigger = fixture.nativeElement.querySelector(
            '[data-cy="sp-user-preferences"]',
        ) as HTMLButtonElement;
        return { fixture, trigger, user$, logout, darkMode$, profileSaved$ };
    }

    it.each([false, true])(
        'shows the same identity and commands when collapsed is %s',
        async collapsed => {
            const { fixture, trigger, logout } = setup(collapsed);
            const navigate = vi
                .spyOn(TestBed.inject(Router), 'navigate')
                .mockResolvedValue(true);
            expect(trigger.querySelector('.avatar').textContent.trim()).toBe(
                'MW',
            );
            expect(!!trigger.querySelector('.name')).toBe(!collapsed);
            expect(trigger.getAttribute('aria-label')).toContain('Mara Weber');
            trigger.click();
            fixture.detectChanges();
            await fixture.whenStable();
            const panel = document.querySelector('.sp-account-menu');
            expect(trigger.getAttribute('aria-expanded')).toBe('true');
            expect(panel.classList.contains('mat-menu-above')).toBe(true);
            expect(panel.textContent).toContain('Mara Weber');
            expect(panel.textContent).toContain('mara.weber@example.org');
            expect(panel.querySelectorAll('[role=menuitem]').length).toBe(3);
            panel
                .querySelector<HTMLButtonElement>('[data-cy="sp-logout"]')
                .click();
            expect(logout).toHaveBeenCalledOnce();
            expect(navigate).toHaveBeenCalledWith(['login']);
        },
    );

    it('keeps an email-only identity compact on the sidebar and complete in the menu', () => {
        const { fixture, trigger, user$ } = setup(false);
        user$.next({ displayName: '  ', username: 'alice.smith@example.org' });
        fixture.detectChanges();
        expect(trigger.querySelector('.avatar').textContent.trim()).toBe('AS');
        trigger.click();
        fixture.detectChanges();
        const identity = document.querySelector('.sp-account-menu .identity');
        expect(trigger.querySelector('.name').textContent.trim()).toBe(
            'alice.smith',
        );
        expect(identity.querySelector('span').textContent.trim()).toBe(
            'alice.smith@example.org',
        );
    });

    it('reflects name changes only for the current account, even during the initial load', () => {
        const initial = new Subject();
        const { fixture, trigger, user$, profileSaved$ } = setup(
            false,
            vi.fn().mockReturnValue(initial),
        );
        const { username } = user$.value;
        profileSaved$.next({ username, fullName: 'June Park' });
        initial.next({ fullName: 'Mara Weber' });
        profileSaved$.next({
            username: 'other@example.org',
            fullName: 'Other User',
        });
        fixture.detectChanges();
        expect(trigger.querySelector('.name').textContent.trim()).toBe(
            'June Park',
        );
        expect(trigger.querySelector('.avatar').textContent.trim()).toBe('JP');
        profileSaved$.next({ username, fullName: '' });
        fixture.detectChanges();
        expect(trigger.querySelector('.name').textContent.trim()).toBe(
            'mara.weber',
        );
    });

    it('applies the active profile and ignores a late response after switching accounts', () => {
        const oldProfile = new Subject();
        const getUserProfile = vi
            .fn()
            .mockReturnValueOnce(oldProfile)
            .mockReturnValueOnce(of({ fullName: 'Alex Lee', darkMode: true }));
        const { fixture, trigger, user$, darkMode$ } = setup(
            false,
            getUserProfile,
        );
        user$.next({ displayName: '', username: 'alex@example.org' });
        oldProfile.next({ fullName: 'Mara Weber', darkMode: false });
        fixture.detectChanges();
        expect(trigger.querySelector('.name').textContent.trim()).toBe(
            'Alex Lee',
        );
        expect(darkMode$.value).toBe(true);
    });
});
