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

import { CdkTrapFocus } from '@angular/cdk/a11y';
import { CdkConnectedOverlay, CdkOverlayOrigin } from '@angular/cdk/overlay';
import { NgTemplateOutlet } from '@angular/common';
import {
    Component,
    viewChild,
    ElementRef,
    TemplateRef,
    contentChild,
    input,
    model,
} from '@angular/core';
import { MatIcon } from '@angular/material/icon';

@Component({
    selector: 'sp-designer-picker',
    templateUrl: './designer-picker.component.html',
    styleUrl: './designer-picker.component.scss',
    imports: [
        CdkConnectedOverlay,
        CdkOverlayOrigin,
        CdkTrapFocus,
        MatIcon,
        NgTemplateOutlet,
    ],
})
export class DesignerPickerComponent {
    readonly label = input.required<string>();
    readonly value = input<string>();
    readonly dataCy = input.required<string>();
    readonly open = model(false);
    readonly options = contentChild.required('pickerOptions', {
        read: TemplateRef,
    });
    private readonly trigger =
        viewChild.required<ElementRef<HTMLButtonElement>>('trigger');
    focus(): void {
        this.trigger().nativeElement.focus();
    }
}
