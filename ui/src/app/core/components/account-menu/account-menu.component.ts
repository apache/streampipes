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

import {
    ChangeDetectionStrategy,
    Component,
    computed,
    inject,
    input,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { MatTooltip } from '@angular/material/tooltip';
import { MatIcon } from '@angular/material/icon';
import { MatDivider } from '@angular/material/divider';
import { TranslatePipe } from '@ngx-translate/core';
import { CurrentUserService } from '@streampipes/shared-ui';
import {
    catchError,
    EMPTY,
    filter,
    map,
    merge,
    of,
    startWith,
    switchMap,
    takeUntil,
} from 'rxjs';
import { ProfileService } from '../../../profile/profile.service';
import { AuthService } from '../../../services/auth.service';

@Component({
    selector: 'sp-account-menu',
    templateUrl: './account-menu.component.html',
    styleUrls: ['./account-menu.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [
        RouterLink,
        MatTooltip,
        MatIcon,
        MatMenuTrigger,
        MatMenu,
        MatDivider,
        MatMenuItem,
        TranslatePipe,
    ],
})
export class AccountMenuComponent {
    readonly collapsed = input.required<boolean>();
    private readonly auth = inject(AuthService);
    private readonly router = inject(Router);
    private readonly currentUser = inject(CurrentUserService);
    private readonly profiles = inject(ProfileService);

    // Keep the account usable while loading profile preferences, and never
    // apply a late response from a previous session.
    protected readonly user = toSignal(
        this.currentUser.user$.pipe(
            switchMap(user => {
                if (!user) return of(undefined);
                const saved = this.profiles.profileSaved$.pipe(
                    filter(profile => profile.username === user.username),
                    map(profile => ({
                        username: user.username,
                        displayName: profile.fullName,
                    })),
                );
                const initial = this.profiles
                    .getUserProfile(user.username)
                    .pipe(
                        takeUntil(saved),
                        map(profile => {
                            this.currentUser.darkMode$.next(profile.darkMode);
                            return {
                                username: user.username,
                                displayName:
                                    profile.fullName || user.displayName,
                            };
                        }),
                        catchError(() => EMPTY),
                    );
                return merge(initial, saved).pipe(startWith(user));
            }),
        ),
    );

    protected readonly name = computed(() => {
        const user = this.user();
        const displayName = user?.displayName?.trim();
        if (displayName && displayName !== user.username) {
            return displayName;
        }
        return user?.username?.split('@')[0] || '';
    });
    protected readonly initials = computed(() => {
        const parts = this.name()
            .split('@')[0]
            .split(/[\s._-]+/)
            .filter(Boolean);
        if (!parts.length) return '';
        const last =
            parts.length > 1 ? Array.from(parts[parts.length - 1])[0] : '';
        return (Array.from(parts[0])[0] + last).toUpperCase();
    });

    protected logout(): void {
        this.auth.logout();
        this.router.navigate(['login']);
    }
}
