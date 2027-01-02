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

import { inject, Injectable } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { fromEvent, skip, Subject } from 'rxjs';
import { CurrentUserService } from '../../services/current-user.service';
import { LocalStorageService } from '../../services/local-storage-settings.service';
import { AssetSelection, readAssetSelection } from './asset-context-index';

interface StoredContext {
    version: 1;
    context: AssetSelection;
}

/** One context per signed-in user and browser origin. Never store translated labels or rows. */
@Injectable({ providedIn: 'root' })
export class AssetContextStore {
    private readonly user = inject(CurrentUserService);
    private readonly storage = inject(LocalStorageService);
    private readonly changes = new Subject<AssetSelection>();
    readonly changes$ = this.changes.asObservable();
    private username = this.user.getCurrentUser()?.username;
    private current = this.read();

    constructor() {
        this.user.user$?.pipe(skip(1), takeUntilDestroyed()).subscribe(user => {
            if (user?.username !== this.username) {
                this.username = user?.username;
                this.current = this.username ? this.read() : undefined;
                this.changes.next(this.current ?? {});
            }
        });
        if (typeof window !== 'undefined') {
            fromEvent<StorageEvent>(window, 'storage')
                .pipe(takeUntilDestroyed())
                .subscribe(event => {
                    if (event.key === null || event.key === 'sp-' + this.key) {
                        this.current = this.read();
                        this.changes.next(this.current ?? {});
                    }
                });
        }
    }

    private get key(): string {
        return 'asset-context-v1' + (this.username ? '-' + this.username : '');
    }

    /** Undefined permits one-time migration. An explicit reset must take precedence over old view filters. */
    get selection(): AssetSelection | undefined {
        return this.current;
    }

    save(context: AssetSelection): void {
        if (JSON.stringify(context) === JSON.stringify(this.current)) return;
        this.current = context;
        this.storage.set<StoredContext>(this.key, { version: 1, context });
        this.changes.next(context);
    }

    private read(): AssetSelection | undefined {
        const saved = this.storage.get<StoredContext>(this.key, undefined);
        return saved?.version === 1
            ? readAssetSelection(saved.context)
            : undefined;
    }
}
