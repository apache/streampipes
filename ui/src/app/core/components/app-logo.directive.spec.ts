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

import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { AppConstants } from '../../services/app.constants';
import { AppLogoDirective } from './app-logo.directive';

@Component({
    imports: [AppLogoDirective],
    template: `<img spAppLogo="default" /><img spAppLogo="navigation" />`,
})
class LogoHostComponent {}

describe('AppLogoDirective', () => {
    function logos(paths = {}) {
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: AppConstants,
                    useValue: { APP_NAME: 'Example', ...paths },
                },
            ],
        });
        const fixture = TestBed.createComponent(LogoHostComponent);
        fixture.detectChanges();
        const host: HTMLElement = fixture.nativeElement;
        return Array.from(host.querySelectorAll('img'), img => [
            img.getAttribute('src'),
            img.alt,
        ]);
    }

    it('supports existing deployments with only the application name', () => {
        expect(logos()).toEqual([
            ['assets/img/sp/logo.png', 'Example'],
            ['assets/img/sp/logo-navigation.png', 'Example'],
        ]);
    });

    it('uses the supplied logo for each background', () => {
        expect(
            logos({ LOGO_URL: 'light.svg', NAVIGATION_LOGO_URL: 'dark.svg' }),
        ).toEqual([
            ['light.svg', 'Example'],
            ['dark.svg', 'Example'],
        ]);
    });

    it('falls back independently when only one asset is configured', () => {
        expect(logos({ LOGO_URL: 'brand.svg' })[1][0]).toBe(
            'assets/img/sp/logo-navigation.png',
        );
    });
});
