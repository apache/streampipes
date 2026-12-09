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
import {
    FreeTextStaticProperty,
    PipelineElementTemplate,
} from '@streampipes/platform-services';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { PipelineElementTemplateConfigComponent } from './pipeline-element-template-config.component';

const DATASET_SINK_APP_ID = 'org.apache.streampipes.sinks.internal.jvm.dataset';

function freeText(internalName: string, value: string): FreeTextStaticProperty {
    const sp = new FreeTextStaticProperty();
    sp.internalName = internalName;
    sp.value = value;
    return sp;
}

describe('PipelineElementTemplateConfigComponent', () => {
    function setup(appId: string) {
        const component = Object.create(
            PipelineElementTemplateConfigComponent.prototype,
        ) as PipelineElementTemplateConfigComponent;
        Object.assign(component, {
            appId,
            template: new PipelineElementTemplate(),
            templateConfigs: [],
            staticProperties: [
                freeText('db_measurement', 'My dataset'),
                freeText('dataset_id', 'dataset-id'),
            ],
            pipelineElementTemplateService: {
                getPipelineElementTemplates: () => of([]),
            },
        });
        component.ngOnInit();
        return component;
    }

    it('leaves the core-managed dataset ID of a dataset sink out of the template', () => {
        const component = setup(DATASET_SINK_APP_ID);

        expect(
            component.templateStaticProperties.map(sp => sp.internalName),
        ).toEqual(['db_measurement']);
        expect(
            component.templateConfigs.some(config => config.has('dataset_id')),
        ).toBe(false);
    });

    it('keeps a property of the same name for other elements', () => {
        const component = setup('org.example.other');

        expect(component.templateStaticProperties).toHaveLength(2);
        expect(
            component.templateConfigs.some(config => config.has('dataset_id')),
        ).toBe(true);
    });
});
