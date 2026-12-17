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

import { OverlayContainer } from '@angular/cdk/overlay';
import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { describe, expect, it } from 'vitest';
import { FieldOrderConfigComponent } from './field-order-config/field-order-config.component';
import { SelectMultiplePropertiesConfigComponent } from './select-multiple-properties-config/select-multiple-properties-config.component';
import { SelectSinglePropertyConfigComponent } from './select-single-property-config/select-single-property-config.component';

describe('Chart field selectors', () => {
    it('shows field names and distinguishes aggregations without repeating the dataset', async () => {
        TestBed.configureTestingModule({
            providers: [provideTranslateService()],
        });
        const fields = [
            { fullDbName: 'activity', runtimeName: 'activity' },
            {
                fullDbName: 'mean_speed',
                runtimeName: 'speed',
                aggregation: 'MEAN',
            },
            {
                fullDbName: 'max_speed',
                runtimeName: 'speed',
                aggregation: 'MAX',
            },
        ].map(field => ({
            ...field,
            measure: 'asset-model-plant-simulation-line-001-1-aggregated-log',
            sourceIndex: 0,
        }));
        const labels = ['activity', 'speed · MEAN', 'speed · MAX'];
        const columns = TestBed.createComponent(
            SelectMultiplePropertiesConfigComponent,
        );
        columns.componentRef.setInput('availableProperties', fields);
        columns.detectChanges();
        const text = (element: Element) => element.textContent.trim();
        const panel: HTMLElement = columns.nativeElement;
        expect(
            Array.from(panel.querySelectorAll('mat-checkbox'), text),
        ).toEqual(labels);

        const order = TestBed.createComponent(FieldOrderConfigComponent);
        order.componentRef.setInput('selectedFields', fields);
        order.componentRef.setInput('sectionTitle', 'Column order');
        order.detectChanges();
        expect(text(order.nativeElement.querySelector('summary small'))).toBe(
            labels.join(' → '),
        );

        const single = TestBed.createComponent(
            SelectSinglePropertyConfigComponent,
        );
        single.componentRef.setInput('availableProperties', fields);
        single.componentRef.setInput('selectedProperty', fields[1]);
        single.detectChanges();
        await single.whenStable();
        single.detectChanges();
        const select: HTMLElement =
            single.nativeElement.querySelector('mat-select');
        expect(text(select)).toBe(labels[1]);
        select.click();
        single.detectChanges();
        const overlay = TestBed.inject(OverlayContainer).getContainerElement();
        expect(
            Array.from(overlay.querySelectorAll('mat-option'), text),
        ).toEqual(labels);
    });
});
