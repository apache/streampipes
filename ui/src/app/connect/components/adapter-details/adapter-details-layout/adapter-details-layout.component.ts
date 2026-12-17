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
    Input,
    ChangeDetectionStrategy,
} from '@angular/core';
import { AdapterDescription } from '@streampipes/platform-services';
import {
    CurrentUserService,
    KeyboardShortcutService,
    SpBasicViewComponent,
    SpElementIdComponent,
    SpLabelComponent,
    SpNavigationItem,
    SpPageHeaderComponent,
    SpPageNavTabsComponent,
    SpSpinnerComponent,
} from '@streampipes/shared-ui';
import { TranslatePipe } from '@ngx-translate/core';
import { Router } from '@angular/router';
import { UserPrivilege } from '../../../../core/auth/user-privilege.enum';

@Component({
    selector: 'sp-adapter-details-layout',
    templateUrl: './adapter-details-layout.component.html',
    styleUrl: './adapter-details-layout.component.scss',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        SpBasicViewComponent,
        SpElementIdComponent,
        SpLabelComponent,
        SpPageHeaderComponent,
        SpPageNavTabsComponent,
        SpSpinnerComponent,
        TranslatePipe,
    ],
})
export class SpAdapterDetailsLayoutComponent {
    private shortcutService = inject(KeyboardShortcutService);
    private currentUserService = inject(CurrentUserService);
    private router = inject(Router);

    constructor() {
        const shortcutReg = this.shortcutService.register('adapter-details', [
            { key: 'e', action: () => this.onShortcutEdit() },
        ]);
        inject(DestroyRef).onDestroy(() => shortcutReg.unregister());
    }

    private onShortcutEdit(): void {
        if (
            this.adapter?.elementId &&
            !this.adapterNotFound &&
            this.currentUserService.hasRole(
                UserPrivilege.PRIVILEGE_WRITE_ADAPTER,
            )
        ) {
            this.router.navigate(['connect', 'edit', this.adapter.elementId]);
        }
    }

    @Input()
    adapter: AdapterDescription;

    @Input()
    adapterNotFound = false;

    @Input({ required: true })
    tabs: SpNavigationItem[];

    @Input({ required: true })
    activeLink: string;
}
