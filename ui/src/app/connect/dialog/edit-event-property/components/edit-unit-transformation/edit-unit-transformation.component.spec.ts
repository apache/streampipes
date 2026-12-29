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
import { TestBed } from '@angular/core/testing';
import { EventPropertyPrimitive } from '@streampipes/platform-services';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it } from 'vitest';
import { RestService } from '../../../../services/rest.service';
import { EditUnitTransformationComponent } from './edit-unit-transformation.component';

describe('EditUnitTransformationComponent', () => {
    const celsius = { resource: 'unit:celsius', label: 'Degree Celsius' };
    const fahrenheit = {
        resource: 'unit:fahrenheit',
        label: 'Degree Fahrenheit',
    };

    let component: EditUnitTransformationComponent;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: RestService,
                    useValue: {
                        getAllUnitDescriptions: () => of([celsius, fahrenheit]),
                        getFittingUnits: () => of([celsius, fahrenheit]),
                    },
                },
            ],
        });
        component = TestBed.runInInjectionContext(
            () => new EditUnitTransformationComponent(),
        );
        component.cachedProperty = new EventPropertyPrimitive();
        component.cachedProperty.measurementUnit = fahrenheit.resource;
        component.cachedProperty.additionalMetadata = {
            fromMeasurementUnit: celsius.resource,
            toMeasurementUnit: fahrenheit.resource,
        };
        component.ngOnInit();
    });

    it('restores the source unit when the conversion is switched off', () => {
        component.transformUnit();

        expect(component.cachedProperty.measurementUnit).toBe(celsius.resource);
        expect(component.cachedProperty.additionalMetadata).toEqual({
            fromMeasurementUnit: celsius.resource,
            toMeasurementUnit: undefined,
        });
    });
});
