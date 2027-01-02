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
import { SystemNotificationService } from '@streampipes/platform-services';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { of, Subject } from 'rxjs';
import { SpSystemNotificationComponent } from './system-notification.component';

describe('System notification strip', () => {
    afterEach(() => {
        vi.useRealTimers();
    });

    it('announces only active critical messages as alerts and resets on downgrade', () => {
        vi.useFakeTimers();
        const changed$ = new Subject<void>();
        const getActiveNotification = vi.fn();
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: SystemNotificationService,
                    useValue: { changed$, getActiveNotification },
                },
            ],
        });
        const fixture = TestBed.createComponent(SpSystemNotificationComponent);
        const host = fixture.nativeElement as HTMLElement;
        fixture.detectChanges();

        for (const [type, tone, role] of [
            ['INFO', 'info', 'status'],
            ['CRITICAL', 'error', 'alert'],
            ['WARNING', 'warning', 'status'],
        ]) {
            getActiveNotification.mockReturnValue(
                of({ enabled: true, type, message: type }),
            );
            changed$.next();
            fixture.detectChanges();
            expect(host.getAttribute('role')).toBe(role);
            expect(
                host.querySelector('.notice').getAttribute('data-tone'),
            ).toBe(tone);
            expect(host.querySelector('mat-icon').textContent.trim()).toBe(
                tone,
            );
        }
        getActiveNotification.mockReturnValue(
            of({ enabled: false, type: 'CRITICAL' }),
        );
        changed$.next();
        fixture.detectChanges();
        expect(host.getAttribute('role')).toBe('status');
        expect(host.childElementCount).toBe(0);
    });

    it('shows a live notice only while it is active and removes expired notices', () => {
        vi.useFakeTimers();
        const changed$ = new Subject<void>();
        const getActiveNotification = vi
            .fn()
            .mockReturnValueOnce(of({ enabled: false }))
            .mockReturnValueOnce(
                of({
                    enabled: true,
                    type: 'WARNING',
                    message: 'Maintenance',
                    expiresAtMillis: Date.now() + 2000,
                }),
            );
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: SystemNotificationService,
                    useValue: { changed$, getActiveNotification },
                },
            ],
        });
        const fixture = TestBed.createComponent(SpSystemNotificationComponent);
        const host = fixture.nativeElement as HTMLElement;
        fixture.detectChanges();
        vi.advanceTimersByTime(0);
        fixture.detectChanges();
        expect(host.childElementCount).toBe(0);
        changed$.next();
        fixture.detectChanges();
        expect(
            host.querySelector('[data-tone="warning"]').textContent,
        ).toContain('Maintenance');
        vi.advanceTimersByTime(2000);
        fixture.detectChanges();
        expect(host.childElementCount).toBe(0);
    });
});
