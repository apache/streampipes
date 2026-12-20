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
    DestroyRef,
    Component,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import { BaseAssetDetailsDirective } from '../base-asset-details.directive';
import {
    LocationConfig,
    LocationConfigService,
    SpAsset,
} from '@streampipes/platform-services';
import { SpAssetTopBannerComponent } from './asset-top-banner/asset-top-banner.component';
import {
    CurrentUserService,
    KeyboardShortcutService,
    SpBasicViewComponent,
    SpPageHeaderComponent,
    SplitSectionComponent,
} from '@streampipes/shared-ui';
import { MatButton } from '@angular/material/button';
import { MatMenu, MatMenuTrigger } from '@angular/material/menu';
import { MatTooltip } from '@angular/material/tooltip';
import { MatIcon } from '@angular/material/icon';
import { SpAssetSelectionMenuComponent } from '../edit-asset/asset-selection-menu/asset-selection-menu.component';
import { AssetDetailsCustomFieldsComponent } from '../edit-asset/asset-details-panel/asset-details-basics/asset-details-custom-fields/asset-details-custom-fields.component';
import { ViewAssetLinksComponent } from './view-asset-links/view-asset-links.component';
import { TranslatePipe } from '@ngx-translate/core';
import { Router } from '@angular/router';
import { UserPrivilege } from '../../../../core/auth/user-privilege.enum';

@Component({
    selector: 'sp-view-asset',
    templateUrl: './view-asset.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpAssetTopBannerComponent,
        SpBasicViewComponent,
        SpPageHeaderComponent,
        MatButton,
        MatMenuTrigger,
        MatTooltip,
        MatIcon,
        MatMenu,
        SpAssetSelectionMenuComponent,
        SplitSectionComponent,
        AssetDetailsCustomFieldsComponent,
        ViewAssetLinksComponent,
        TranslatePipe,
    ],
})
export class SpViewAssetComponent extends BaseAssetDetailsDirective {
    private shortcutService = inject(KeyboardShortcutService);
    private currentUserService = inject(CurrentUserService);
    private router = inject(Router);

    constructor() {
        super();
        const shortcutReg = this.shortcutService.register('asset-view', [
            { key: 'e', action: () => this.onShortcutEdit() },
        ]);
        inject(DestroyRef).onDestroy(() => shortcutReg.unregister());
    }

    private onShortcutEdit(): void {
        if (
            this.asset?.elementId &&
            this.currentUserService.hasRole(
                UserPrivilege.PRIVILEGE_WRITE_ASSETS,
            )
        ) {
            this.router.navigate([
                'assets',
                'details',
                this.asset.elementId,
                'edit',
            ]);
        }
    }

    locationConfig: LocationConfig;

    private locationConfigService = inject(LocationConfigService);

    onAssetAvailable() {
        this.locationConfigService
            .getLocationConfig()
            .subscribe(config => (this.locationConfig = config));
    }

    getSubassetCount(asset: SpAsset): number {
        if (!asset?.assets || asset.assets.length === 0) {
            return 0;
        }
        return asset.assets.reduce(
            (sum, child) => sum + 1 + this.getSubassetCount(child),
            0,
        );
    }
}
