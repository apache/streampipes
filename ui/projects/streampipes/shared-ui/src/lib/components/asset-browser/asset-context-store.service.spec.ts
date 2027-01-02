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
import { BehaviorSubject } from 'rxjs';
import { describe, expect, it, afterEach } from 'vitest';
import { CurrentUserService } from '../../services/current-user.service';
import { AssetContextStore } from './asset-context-store.service';

describe('Shared browser asset context', () => {
    const key = 'sp-asset-context-v1-alice';
    const selection = {
        site: ['s1'],
        area: [JSON.stringify(['s1', 'Hall'])],
        type: ['UNIT'],
    };
    const setup = () => {
        const user$ = new BehaviorSubject({ username: 'alice' });
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: CurrentUserService,
                    useValue: { user$, getCurrentUser: () => user$.value },
                },
            ],
        });
        return { store: TestBed.inject(AssetContextStore), user$ };
    };
    afterEach(() => {
        TestBed.resetTestingModule();
        localStorage.removeItem(key);
        localStorage.removeItem('sp-asset-context-v1-bob');
    });
    it('restores persisted IDs after a fresh application start and separates users', () => {
        setup().store.save(selection);
        TestBed.resetTestingModule();
        const { store, user$ } = setup();
        expect(store.selection).toEqual(selection);
        user$.next(undefined);
        expect(store.selection).toBeUndefined();
        user$.next({ username: 'bob' });
        expect(store.selection).toBeUndefined();
        store.save({ asset: ['other'] });
        user$.next({ username: 'alice' });
        expect(store.selection).toEqual(selection);
    });
    it('reads changes from other browser tabs and respects resets', () => {
        const { store } = setup();
        localStorage.setItem(
            key,
            JSON.stringify({ version: 1, context: selection }),
        );
        window.dispatchEvent(new StorageEvent('storage', { key }));
        expect(store.selection).toEqual(selection);
        localStorage.removeItem(key);
        window.dispatchEvent(new StorageEvent('storage', { key }));
        expect(store.selection).toBeUndefined();
    });
});
