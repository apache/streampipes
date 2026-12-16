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
import {
    FormsModule,
    ReactiveFormsModule,
    ValidatorFn,
    Validators,
} from '@angular/forms';
import { StaticPropertyUtilService } from '../static-property-util.service';
import { SecretStaticProperty } from '@streampipes/platform-services';
import { AbstractValidatedStaticPropertyRenderer } from '../base/abstract-validated-static-property';
import {
    MatError,
    MatFormField,
    MatSuffix,
} from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';

@Component({
    selector: 'sp-app-static-secret-input',
    host: { class: 'flex-row' },
    templateUrl: './static-secret-input.component.html',
    styleUrls: ['./static-secret-input.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FormsModule,
        ReactiveFormsModule,
        MatFormField,
        MatInput,
        MatError,
        MatSuffix,
        MatIconButton,
        MatIcon,
        TranslatePipe,
    ],
})
export class StaticSecretInputComponent
    extends AbstractValidatedStaticPropertyRenderer<SecretStaticProperty>
    implements OnInit
{
    staticPropertyUtil = inject(StaticPropertyUtilService);
    hidden = true;

    ngOnInit() {
        this.addValidator(this.staticProperty.value, this.collectValidators());
        this.enableValidators();
        this.emitUpdate();
    }

    private collectValidators(): ValidatorFn[] {
        const validators: ValidatorFn[] = [];
        if (!this.staticProperty.optional) {
            validators.push(Validators.required);
        }

        return validators;
    }

    emitUpdate() {
        this.applyCompletedConfiguration(
            this.staticProperty.optional ||
                (this.staticPropertyUtil.asFreeTextStaticProperty(
                    this.staticProperty,
                ).value &&
                    this.staticPropertyUtil.asFreeTextStaticProperty(
                        this.staticProperty,
                    ).value !== ''),
        );
    }

    onStatusChange(_status: any) {}

    onValueChange(value: any) {
        if (this.staticProperty.encrypted) {
            // The stored value is encrypted and cannot be edited partially.
            // Clear it so the user enters a new secret from scratch.
            this.staticProperty.encrypted = false;
            value = '';
            this.parentForm.controls[this.fieldName].setValue(value, {
                emitEvent: false,
            });
        }
        this.staticProperty.value = value;
        this.emitUpdate();
    }
}
