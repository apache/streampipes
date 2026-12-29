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

import { describe, it, expect } from 'vitest';
import { BehaviorSubject, of, Subject, throwError } from 'rxjs';
import { TestBed } from '@angular/core/testing';
import {
    AssetManagementService,
    GenericStorageService,
    SpAssetModel,
} from '@streampipes/platform-services';
import { CurrentUserService } from '../../services/current-user.service';
import { LocalStorageService } from '../../services/local-storage-settings.service';
import { SpAssetBrowserService } from './asset-browser.service';

describe('Asset catalog lifecycle', () => {
    function setup() {
        const login = new BehaviorSubject(true);
        const pending = new Subject<SpAssetModel[]>();
        let response = pending.asObservable();
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: CurrentUserService,
                    useValue: { isLoggedIn$: login },
                },
                {
                    provide: AssetManagementService,
                    useValue: { getAllAssets: () => response },
                },
                {
                    provide: GenericStorageService,
                    useValue: { getAllDocuments: () => of([]) },
                },
                {
                    provide: LocalStorageService,
                    useValue: { set: () => undefined },
                },
            ],
        });
        const service = TestBed.inject(SpAssetBrowserService);
        return {
            service,
            login,
            pending,
            fail: () => {
                response = throwError(() => new Error('offline'));
                service.loadAssetData();
            },
        };
    }
    it('ignores late responses after logout', () => {
        const { service, login, pending } = setup();
        login.next(false);
        pending.next([]);
        expect(service.assetData$.value).toBeUndefined();
    });
    it('retains the last good data and reports failed refreshes', () => {
        const { service, pending, fail } = setup();
        pending.next([]);
        const first = service.assetData$.value;
        expect(first.assets).toEqual([]);
        fail();
        expect(service.loadFailed()).toBe(true);
        expect(service.assetData$.value).toBe(first);
    });
});
