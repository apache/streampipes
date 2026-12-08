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
    Component,
    OnInit,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import { UiUpdateService } from '@streampipes/shared-ui';
import { DOCUMENT } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterOutlet } from '@angular/router';
import { slideInAnimation } from './animation';
import { Title } from '@angular/platform-browser';
import { AppConstants } from './services/app.constants';
import { TranslateService } from '@ngx-translate/core';
import { LoadingBarModule } from '@ngx-loading-bar/core';

@Component({
    selector: 'sp-app-root',
    templateUrl: './app.component.html',
    animations: [slideInAnimation],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [LoadingBarModule, RouterOutlet],
})
export class AppComponent implements OnInit {
    private readonly uiUpdateService = inject(UiUpdateService);
    private titleService = inject(Title);
    private appConstants = inject(AppConstants);
    private translate = inject(TranslateService);
    private document = inject(DOCUMENT);

    constructor() {
        const translate = this.translate;

        const supportedLanguages = ['de', 'en', 'pl'];
        const defaultLanguage = 'en';
        this.translate.addLangs(supportedLanguages);
        this.translate.setFallbackLang(defaultLanguage);
        this.translate.onLangChange
            .pipe(takeUntilDestroyed())
            .subscribe(
                ({ lang }) => (this.document.documentElement.lang = lang),
            );
        const browserLang = translate.getBrowserLang();

        this.translate.use(
            supportedLanguages.includes(browserLang)
                ? browserLang
                : defaultLanguage,
        );
    }

    ngOnInit(): void {
        this.uiUpdateService.start();
        this.titleService.setTitle(this.appConstants.APP_TITLE);
    }

    prepareRoute(outlet: RouterOutlet) {
        return (
            outlet &&
            outlet.activatedRouteData &&
            outlet.activatedRouteData.animation
        );
    }
}
