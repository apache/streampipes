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
import { TestBed } from '@angular/core/testing';
import { UntypedFormGroup } from '@angular/forms';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import {
    DataType,
    FreeTextStaticProperty,
    PropertyValueSpecification,
} from '@streampipes/platform-services';
import { beforeEach, describe, expect, it } from 'vitest';
import { StaticFreeInputComponent } from './static-free-input.component';

describe('StaticFreeInputComponent numeric bounds', () => {
    beforeEach(async () => {
        await TestBed.configureTestingModule({
            imports: [StaticFreeInputComponent],
            providers: [provideTranslateService()],
        }).compileComponents();
        const translate = TestBed.inject(TranslateService);
        translate.setTranslation('en', {
            'The value must be at least {{min}}': 'Minimum {{min}}',
            'The value must be at most {{max}}': 'Maximum {{max}}',
        });
        translate.use('en');
    });

    function create(options: Partial<FreeTextStaticProperty>) {
        const fixture = TestBed.createComponent(StaticFreeInputComponent);
        const component = fixture.componentInstance;
        component.staticProperty = Object.assign(new FreeTextStaticProperty(), {
            internalName: 'size',
            requiredDatatype: DataType.INTEGER,
            ...options,
        });
        component.parentForm = new UntypedFormGroup({});
        component.fieldName = 'size';
        const completed: boolean[] = [];
        component.completedConfigurationsEmitter.subscribe(event =>
            completed.push(event.configured),
        );
        fixture.detectChanges();
        return {
            fixture,
            control: component.parentForm.controls['size'],
            completed,
        };
    }

    it('reports the minimum in the text field and updates completion on blur', () => {
        const { fixture, control, completed } = create({
            minValue: 1,
            value: '0',
        });
        const input = fixture.nativeElement.querySelector('input');
        expect(input.type).toBe('text');
        expect(completed).toEqual([false]);
        input.dispatchEvent(new Event('blur'));
        fixture.detectChanges();
        expect(fixture.nativeElement.textContent).toContain('Minimum 1');

        control.setValue('1.5');
        expect(control.invalid).toBe(true);
        control.setValue('1');
        input.dispatchEvent(new Event('blur'));
        expect(completed[completed.length - 1]).toBe(true);
    });

    it('allows an empty optional input and enforces a zero upper bound', () => {
        const { fixture, control } = create({
            optional: true,
            maxValue: 0,
            requiredDatatype: DataType.DOUBLE,
        });
        expect(control.valid).toBe(true);
        control.setValue('-0.5');
        expect(control.valid).toBe(true);
        control.setValue('0');
        expect(control.valid).toBe(true);
        control.setValue('NaN');
        expect(control.invalid).toBe(true);
        control.setValue('0.5');
        control.markAsTouched();
        fixture.detectChanges();
        expect(fixture.nativeElement.textContent).toContain('Maximum 0');
    });

    it('keeps both endpoints inclusive and rejects a missing required value', () => {
        const { control } = create({ minValue: 0, maxValue: 2 });
        expect(control.hasError('required')).toBe(true);
        control.setValue('-1');
        expect(control.hasError('min')).toBe(true);
        control.setValue('0');
        expect(control.valid).toBe(true);
        control.setValue('2');
        expect(control.valid).toBe(true);
        control.setValue('3');
        expect(control.hasError('max')).toBe(true);
    });

    it('keeps the slider for existing value specifications', () => {
        const { fixture } = create({
            valueSpecification: Object.assign(
                new PropertyValueSpecification(),
                {
                    minValue: 0,
                    maxValue: 10,
                    step: 1,
                },
            ),
            value: '5',
        });
        expect(fixture.nativeElement.querySelector('mat-slider')).toBeTruthy();
    });
});
