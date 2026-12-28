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

import { inject, Injectable, signal } from '@angular/core';
import {
    BehaviorSubject,
    distinctUntilChanged,
    map,
    Observable,
    skip,
    Subscription,
    zip,
} from 'rxjs';
import {
    AssetConstants,
    AssetLinkType,
    AssetManagementService,
    GenericStorageService,
} from '@streampipes/platform-services';
import { AssetBrowserData } from './asset-browser.model';
import { LocalStorageService } from '../../services/local-storage-settings.service';
import { CurrentUserService } from '../../services/current-user.service';

@Injectable({ providedIn: 'root' })
export class SpAssetBrowserService {
    private static readonly ASSET_DATA_REFRESH_KEY =
        'asset-browser-data-refresh';

    assetData$ = new BehaviorSubject<AssetBrowserData>(undefined);
    readonly loadFailed = signal(false);
    private request?: Subscription;

    private genericStorageService = inject(GenericStorageService);
    private assetService = inject(AssetManagementService);
    private localStorageService = inject(LocalStorageService);
    private currentUserService = inject(CurrentUserService);

    constructor() {
        this.listenForDataRefresh();
        this.currentUserService.isLoggedIn$
            .pipe(skip(1), distinctUntilChanged())
            .subscribe(isLoggedIn => {
                if (isLoggedIn) {
                    this.loadAssetData();
                } else {
                    this.resetState();
                }
            });
        this.loadAssetData();
    }

    getAssetLinkType$(linkType: string): Observable<AssetLinkType | undefined> {
        return this.assetData$.pipe(
            map(data =>
                data?.assetLinks.find(link => link.linkType === linkType),
            ),
            distinctUntilChanged(),
        );
    }

    loadAssetData(): void {
        this.request?.unsubscribe();
        this.loadFailed.set(false);
        const assets$ = this.assetService.getAllAssets();
        const assetLinks$ = this.genericStorageService.getAllDocuments(
            AssetConstants.ASSET_LINK_TYPES_DOC_NAME,
        );
        const sites$ = this.genericStorageService.getAllDocuments(
            AssetConstants.ASSET_SITES_APP_DOC_NAME,
        );
        const labels$ = this.genericStorageService.getAllDocuments('sp-labels');

        this.request = zip([assets$, assetLinks$, sites$, labels$]).subscribe({
            next: res => {
                this.assetData$.next({
                    assets: res[0].sort((a, b) =>
                        a.assetName.localeCompare(b.assetName),
                    ),
                    assetLinks: res[1],
                    sites: res[2],
                    labels: res[3].sort((a, b) =>
                        a.label.localeCompare(b.label),
                    ),
                });
            },
            error: () => this.loadFailed.set(true),
        });
    }

    refreshBrowserAssetData(): void {
        this.loadAssetData();
        this.localStorageService.set(
            SpAssetBrowserService.ASSET_DATA_REFRESH_KEY,
            {
                updatedAt: Date.now(),
            },
        );
    }

    private resetState(): void {
        this.request?.unsubscribe();
        this.loadFailed.set(false);
        this.assetData$.next(undefined);
    }

    private listenForDataRefresh(): void {
        if (typeof window === 'undefined') {
            return;
        }

        window.addEventListener('storage', event => {
            if (
                event.key ===
                    `sp-${SpAssetBrowserService.ASSET_DATA_REFRESH_KEY}` &&
                event.newValue !== null
            ) {
                this.loadAssetData();
            }
        });
    }
}
