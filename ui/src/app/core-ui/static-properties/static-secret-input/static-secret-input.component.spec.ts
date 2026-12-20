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

import '@angular/compiler';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { UntypedFormGroup } from '@angular/forms';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { SecretStaticProperty } from '@streampipes/platform-services';
import { provideTranslateService } from '@ngx-translate/core';
import { beforeEach, describe, expect, it } from 'vitest';
import { StaticSecretInputComponent } from './static-secret-input.component';

describe('StaticSecretInputComponent', () => {
    let fixture: ComponentFixture<StaticSecretInputComponent>;
    let component: StaticSecretInputComponent;
    let input: HTMLInputElement;
    let toggleButton: HTMLButtonElement;

    beforeEach(async () => {
        await TestBed.configureTestingModule({
            imports: [StaticSecretInputComponent],
            providers: [provideNoopAnimations(), provideTranslateService()],
        }).compileComponents();

        fixture = TestBed.createComponent(StaticSecretInputComponent);
        component = fixture.componentInstance;

        const staticProperty = new SecretStaticProperty();
        staticProperty.internalName = 'apiKey';
        staticProperty.label = 'API key';
        staticProperty.optional = false;
        staticProperty.value = 'secret-value';
        staticProperty.encrypted = true;

        component.staticProperty = staticProperty;
        component.parentForm = new UntypedFormGroup({});
        component.fieldName = 'apiKey';
        fixture.detectChanges();

        input = fixture.nativeElement.querySelector('input');
        toggleButton = fixture.nativeElement.querySelector(
            '[data-cy="toggle-secret-visibility-apiKey"]',
        );
    });

    it('hides the visibility toggle while the stored value is encrypted', () => {
        expect(input.type).toBe('password');
        expect(input.value).toBe('secret-value');
        expect(toggleButton).toBeNull();
        expect(component.staticProperty.encrypted).toBe(true);
    });

    it('clears the encrypted value on first edit and shows the toggle', () => {
        // Simulate a single keystroke on the ciphertext, e.g. deleting a char
        component.parentForm.get('apiKey')?.setValue('secret-valu');
        fixture.detectChanges();

        expect(component.staticProperty.encrypted).toBe(false);
        expect(component.parentForm.get('apiKey')?.value).toBe('');
        expect(component.staticProperty.value).toBe('');
        expect(input.value).toBe('');

        toggleButton = fixture.nativeElement.querySelector(
            '[data-cy="toggle-secret-visibility-apiKey"]',
        );
        expect(toggleButton).not.toBeNull();
    });

    it('shows the toggle after entering a new value and keeps the value unchanged', () => {
        component.parentForm.get('apiKey')?.setValue('secret-valu');
        component.parentForm.get('apiKey')?.setValue('new-secret');
        fixture.detectChanges();

        toggleButton = fixture.nativeElement.querySelector(
            '[data-cy="toggle-secret-visibility-apiKey"]',
        );

        expect(component.staticProperty.encrypted).toBe(false);
        expect(toggleButton).not.toBeNull();
        expect(input.type).toBe('password');
        expect(toggleButton.type).toBe('button');
        expect(toggleButton.getAttribute('aria-label')).toBe('Show secret');

        toggleButton.click();
        fixture.detectChanges();

        expect(input.type).toBe('text');
        expect(toggleButton.getAttribute('aria-label')).toBe('Hide secret');
        expect(component.parentForm.get('apiKey')?.value).toBe('new-secret');
        expect(component.staticProperty.value).toBe('new-secret');

        toggleButton.click();
        fixture.detectChanges();

        expect(input.type).toBe('password');
        expect(toggleButton.getAttribute('aria-label')).toBe('Show secret');
        expect(component.parentForm.get('apiKey')?.value).toBe('new-secret');
        expect(component.staticProperty.value).toBe('new-secret');
    });
});
