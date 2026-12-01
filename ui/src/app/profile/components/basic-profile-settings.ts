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

import { ProfileService } from '../profile.service';
import { UserAccount } from '@streampipes/platform-services';
import { Directive, inject } from '@angular/core';
import { AppConstants } from '../../services/app.constants';
import { AuthService } from '../../services/auth.service';
import {
    CurrentUserService,
    JwtTokenStorageService,
    UI_UPDATE_RELOAD,
} from '@streampipes/shared-ui';
import { finalize } from 'rxjs';

@Directive()
export abstract class BasicProfileSettings {
    protected profileService = inject(ProfileService);
    public appConstants = inject(AppConstants);
    protected currentUserService = inject(CurrentUserService);
    protected authService = inject(AuthService);

    private readonly tokenStorage = inject(JwtTokenStorageService);
    private readonly reload = inject(UI_UPDATE_RELOAD);

    userData: UserAccount;
    profileLoaded = false;
    profileUpdating = false;
    errorMessage: string;

    selectedLanguage = 'browser';

    receiveUserData() {
        this.profileService
            .getUserProfile(this.currentUserService.user$.getValue().username)
            .subscribe(userData => {
                userData.language ??= 'browser';
                this.userData = userData;
                this.onUserDataReceived();
                this.profileLoaded = true;
            });
    }

    saveProfileSettings() {
        if (this.profileUpdating) {
            return;
        }
        this.profileUpdating = true;
        this.errorMessage = '';
        const profile = { ...this.userData, language: this.selectedLanguage };
        this.profileService
            .updateUserProfile(profile)
            .pipe(finalize(() => (this.profileUpdating = false)))
            .subscribe({
                next: response => {
                    if (!response.success) {
                        this.errorMessage = response.notifications[0].title;
                        return;
                    }
                    const user = this.tokenStorage.getUser();
                    if (user?.username !== profile.username) {
                        return;
                    }
                    if ((user.language ?? 'browser') !== profile.language) {
                        this.tokenStorage.saveUser({
                            ...user,
                            language: profile.language,
                        });
                        this.reload();
                    } else {
                        this.receiveUserData();
                    }
                },
                error: error => {
                    this.errorMessage =
                        error.error?.notifications?.[0]?.title ?? error.message;
                },
            });
    }

    abstract onUserDataReceived();
}
