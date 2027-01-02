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
    inject,
    OnInit,
    ViewChild,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    FormsModule,
    ReactiveFormsModule,
    ValidatorFn,
    Validators,
} from '@angular/forms';
import {
    DataType,
    FreeTextStaticProperty,
    SemanticType,
} from '@streampipes/platform-services';
import {
    ValidateNumber,
    ValidateString,
    ValidateUrl,
} from '../input.validator';
import { AbstractValidatedStaticPropertyRenderer } from '../base/abstract-validated-static-property';
import { QuillEditorComponent } from 'ngx-quill';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { CdkTextareaAutosize } from '@angular/cdk/text-field';
import { MatError, MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatSlider, MatSliderThumb } from '@angular/material/slider';
import { MatChip, MatChipSet } from '@angular/material/chips';

@Component({
    selector: 'sp-app-static-free-input',
    host: { class: 'flex-row' },
    templateUrl: './static-free-input.component.html',
    styleUrls: ['./static-free-input.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FormsModule,
        ReactiveFormsModule,
        MatFormField,
        MatInput,
        MatError,
        MatSlider,
        MatSliderThumb,
        MatChip,
        MatChipSet,
        QuillEditorComponent,
        TranslatePipe,
    ],
})
export class StaticFreeInputComponent
    extends AbstractValidatedStaticPropertyRenderer<FreeTextStaticProperty>
    implements OnInit
{
    translateService = inject(TranslateService);
    quillModules: any = {
        toolbar: [
            ['bold', 'italic', 'underline', 'strike'],
            [{ header: 1 }, { header: 2 }],
            [{ size: ['small', false, 'large', 'huge'] }],
            [{ header: [1, 2, 3, 4, 5, 6, false] }],
            [{ color: [] }, { background: [] }],
        ],
    };

    quillModulesFontFormat: any = {
        toolbar: [['bold', 'italic', 'underline', 'strike']],
    };

    @ViewChild('textEditor', { static: false })
    quillEditorComponent: QuillEditorComponent;

    @ViewChild('autosize') autosize: CdkTextareaAutosize;

    constructor() {
        super();
    }

    ngOnInit() {
        this.addValidator(this.staticProperty.value, this.collectValidators());
        this.enableValidators();
        this.emitUpdate();
    }

    collectValidators() {
        const validators: ValidatorFn[] = [];
        const {
            minValue,
            maxValue,
            optional,
            requiredDatatype,
            requiredDomainProperty,
        } = this.staticProperty;
        const bounded = minValue != null || maxValue != null;
        if (optional && !bounded) {
            return validators;
        }
        if (!optional) {
            validators.push(Validators.required);
        }
        if (
            bounded ||
            DataType.isNumberType(requiredDatatype) ||
            DataType.isNumberType(requiredDomainProperty)
        ) {
            validators.push(ValidateNumber);
            if (bounded && DataType.isIntegerType(requiredDatatype)) {
                validators.push(Validators.pattern(/^[+-]?\d+$/));
                this.errorMessage = this.translateService.instant(
                    'Please enter an integer',
                );
            } else {
                this.errorMessage = this.translateService.instant(
                    'The value should be a number',
                );
            }
            if (minValue != null) {
                validators.push(Validators.min(minValue));
            }
            if (maxValue != null) {
                validators.push(Validators.max(maxValue));
            }
        } else if (requiredDomainProperty === SemanticType.SO_URL) {
            validators.push(ValidateUrl);
            this.errorMessage = this.translateService.instant(
                'Please enter a valid URL',
            );
        } else if (requiredDatatype === DataType.STRING) {
            validators.push(ValidateString);
            this.errorMessage = this.translateService.instant(
                'Please enter a valid String',
            );
        }

        return validators;
    }

    emitUpdate() {
        this.applyCompletedConfiguration(this.fieldValid);
    }

    onStatusChange(_status: any) {}

    onValueChange(value: any) {
        this.staticProperty.value = value;
        this.parentForm.updateValueAndValidity();
    }

    applyPlaceholder(runtimeName) {
        const valueToInsert = '#' + runtimeName + '#';
        if (this.quillEditorComponent) {
            const currentIndex =
                this.quillEditorComponent.quillEditor.selection.savedRange
                    .index;
            this.quillEditorComponent.quillEditor.insertText(
                currentIndex,
                valueToInsert,
                'user',
            );
        } else {
            this.parentForm.controls[this.fieldName].setValue(
                this.parentForm.controls[this.fieldName].value +
                    ' ' +
                    valueToInsert,
            );
        }
    }

    formatLabel(value: number) {
        if (!Number.isInteger(value)) {
            value = Number(value.toFixed(1));
        }
        return String(value);
    }
}
