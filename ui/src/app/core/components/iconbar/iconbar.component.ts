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

import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { BaseNavigationComponent } from '../base-navigation.component';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import { UpperCasePipe } from '@angular/common';
import { AccountMenuComponent } from '../account-menu/account-menu.component';
import { AppLogoDirective } from '../app-logo.directive';

@Component({
    selector: 'sp-iconbar',
    templateUrl: './iconbar.component.html',
    styleUrls: ['./iconbar.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        AccountMenuComponent,
        AppLogoDirective,
        MatIcon,
        TranslatePipe,
        UpperCasePipe,
    ],
})
export class IconbarComponent
    extends BaseNavigationComponent
    implements OnInit
{
    ngOnInit(): void {
        super.onInit();
    }
}
