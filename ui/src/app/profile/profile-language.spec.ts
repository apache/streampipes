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

import { provideHttpClient } from '@angular/common/http';
import {
    HttpTestingController,
    provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
    TranslatePipe,
    TranslateService,
    provideTranslateService,
} from '@ngx-translate/core';
import {
    JwtTokenStorageService,
    UI_UPDATE_RELOAD,
} from '@streampipes/shared-ui';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AppComponent } from '../app.component';
import { StreampipesComponent } from '../core/components/streampipes/streampipes.component';
import { AuthService } from '../services/auth.service';
import { GeneralProfileSettingsComponent } from './components/general/general-profile-settings.component';

const username = 'tester@example.org';
const user = { username, language: 'en', roles: ['ROLE_USER'] };
const profile = { principalId: 'tester', ...user };
const profilePath = '/streampipes-backend/api/v2/users';
const reload = vi.fn();

function startApp() {
    TestBed.configureTestingModule({
        providers: [
            provideHttpClient(),
            provideHttpClientTesting(),
            provideRouter([]),
            provideTranslateService(),
            { provide: UI_UPDATE_RELOAD, useValue: reload },
        ],
    });
    TestBed.overrideComponent(StreampipesComponent, {
        set: { template: "{{ 'Home' | translate }}", imports: [TranslatePipe] },
    });
    const translate = TestBed.inject(TranslateService);
    translate.setTranslation('de', { Home: 'Startseite' });
    translate.setTranslation('pl', { Home: 'Strona główna' });
    vi.spyOn(translate, 'getBrowserLang').mockReturnValue('pl');
    TestBed.createComponent(AppComponent);
    TestBed.inject(AuthService);
    const shell = TestBed.createComponent(StreampipesComponent);
    shell.detectChanges();
    return shell.nativeElement.textContent;
}

function saveLanguage(language: string) {
    const payload = btoa(
        JSON.stringify({ user, exp: Date.now() / 1000 + 3600 }),
    );
    localStorage.setItem('auth-token', 'e30.' + payload + '.test');
    localStorage.setItem('auth-user', JSON.stringify(user));
    startApp();
    const settings = TestBed.createComponent(
        GeneralProfileSettingsComponent,
    ).componentInstance;
    settings.ngOnInit();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne(profilePath + '/username/' + username).flush(profile);
    settings.selectedLanguage = language;
    settings.saveProfileSettings();
    const save = http.expectOne(profilePath + '/user/tester');
    expect(save.request.body.language).toBe(language);
    expect(TestBed.inject(JwtTokenStorageService).getUser()).toEqual(user);
    expect(reload).not.toHaveBeenCalled();
    return save;
}

describe('profile language', () => {
    afterEach(() => {
        TestBed.inject(HttpTestingController).verify();
        reload.mockClear();
        localStorage.clear();
    });

    it.each([
        ['de', 'Startseite'],
        ['browser', 'Strona główna'],
    ])('restores %s in the next view after saving', (language, label) => {
        saveLanguage(language).flush({ success: true });
        expect(TestBed.inject(JwtTokenStorageService).getUser()).toEqual({
            ...user,
            language,
        });
        expect(reload).toHaveBeenCalledTimes(1);
        TestBed.inject(HttpTestingController).verify();
        TestBed.resetTestingModule();
        expect(startApp()).toBe(label);
    });

    it('stays on the profile after a save with the same language', () => {
        saveLanguage('en').flush({ success: true });
        TestBed.inject(HttpTestingController)
            .expectOne(profilePath + '/username/' + username)
            .flush(profile);
        expect(reload).not.toHaveBeenCalled();
    });

    it('keeps the session and page when the save fails', () => {
        saveLanguage('de').flush(
            {},
            { status: 500, statusText: 'Server error' },
        );
        expect(TestBed.inject(JwtTokenStorageService).getUser()).toEqual(user);
        expect(reload).not.toHaveBeenCalled();
    });
});
