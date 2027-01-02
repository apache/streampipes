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

import { Injectable, inject } from '@angular/core';
import {
    Message,
    PlatformServicesCommons,
    RawUserApiToken,
    UserAccount,
} from '@streampipes/platform-services';
import { HttpClient } from '@angular/common/http';
import { Observable, Subject } from 'rxjs';
import { map, tap } from 'rxjs/operators';

@Injectable({ providedIn: 'root' })
export class ProfileService {
    private http = inject(HttpClient);
    private platformServicesCommons = inject(PlatformServicesCommons);

    private readonly profileSaved = new Subject<
        Pick<UserAccount, 'username' | 'fullName'>
    >();
    readonly profileSaved$ = this.profileSaved.asObservable();

    getUserProfile(username: string): Observable<UserAccount> {
        return this.http.get(this.profilePath + '/username/' + username).pipe(
            map(response => {
                return UserAccount.fromData(response as any);
            }),
        );
    }

    updateUserProfile(userData: UserAccount): Observable<Message> {
        const { username, fullName } = userData;
        return this.http
            .put(this.profilePath + '/user/' + userData.principalId, userData)
            .pipe(
                map(response => {
                    return Message.fromData(response as any);
                }),
                tap(response => {
                    if (response.success)
                        this.profileSaved.next({ username, fullName });
                }),
            );
    }

    updateAppearanceMode(username, darkMode: boolean): Observable<Message> {
        return this.http
            .put(
                `${this.profilePath}/${username}/appearance/mode/${darkMode}`,
                {},
            )
            .pipe(
                map(response => {
                    return Message.fromData(response as any);
                }),
            );
    }

    requestNewApiToken(
        username: string,
        baseToken: RawUserApiToken,
    ): Observable<RawUserApiToken> {
        return this.http
            .post(this.profilePath + '/' + username + '/tokens', baseToken)
            .pipe(
                map(response => {
                    return RawUserApiToken.fromData(response as any);
                }),
            );
    }

    private get profilePath(): string {
        return this.platformServicesCommons.apiBasePath + '/users';
    }
}
