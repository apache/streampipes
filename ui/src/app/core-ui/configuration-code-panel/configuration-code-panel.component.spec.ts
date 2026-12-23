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

import { Clipboard } from '@angular/cdk/clipboard';
import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { describe, expect, it, vi } from 'vitest';
import { ConfigurationCodePanelComponent } from './configuration-code-panel.component';

describe('ConfigurationCodePanelComponent', () => {
    it('shows literal markup and copies the displayed format after switching', () => {
        const copy = vi.fn().mockReturnValue(true);
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                { provide: Clipboard, useValue: { copy } },
            ],
        });
        const fixture = TestBed.createComponent(
            ConfigurationCodePanelComponent,
        );
        const configuration = { name: '<b>value</b>' };
        fixture.componentRef.setInput('configuration', configuration);
        fixture.detectChanges();
        const element = fixture.nativeElement;
        const yaml = element.querySelector('[data-cy="yaml-configuration"]');
        expect(yaml.textContent).toContain('name: <b>value</b>');
        expect(yaml.querySelector('b')).toBeNull();
        const copyButton = element.querySelector('button[aria-label="Copy"]');
        copyButton.click();
        expect(copy).toHaveBeenLastCalledWith(yaml.textContent);

        element.querySelector('mat-button-toggle[value="json"] button').click();
        fixture.detectChanges();
        const json = element.querySelector('[data-cy="json-configuration"]');
        expect(JSON.parse(json.textContent)).toEqual(configuration);
        copyButton.click();
        expect(copy).toHaveBeenLastCalledWith(json.textContent);
    });
});
