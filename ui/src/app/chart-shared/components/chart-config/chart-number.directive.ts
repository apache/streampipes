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
    Directive,
    ElementRef,
    booleanAttribute,
    inject,
    input,
    model,
} from '@angular/core';

// Keep invalid intermediate edits local to the input. Native min, max and step
// constraints determine which values may be sent to a chart.
@Directive({
    selector: 'input[type=number][spChartNumber]',
    host: {
        '[value]': 'spChartNumber() ?? ""',
        '(input)': 'acceptInput()',
        '(blur)': 'restoreValue()',
    },
})
export class ChartNumberDirective {
    readonly spChartNumber = model.required<number>();
    readonly strictlyPositive = input(false, { transform: booleanAttribute });
    private readonly element =
        inject<ElementRef<HTMLInputElement>>(ElementRef).nativeElement;

    acceptInput(): void {
        const value = this.element.valueAsNumber;
        if (!Number.isFinite(value) || !this.element.validity.valid) return;
        if (this.strictlyPositive() && value <= 0) return;
        this.spChartNumber.set(value);
    }

    restoreValue(): void {
        this.element.value = String(this.spChartNumber() ?? '');
    }
}
