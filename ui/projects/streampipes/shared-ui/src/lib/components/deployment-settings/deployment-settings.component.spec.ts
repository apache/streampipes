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

import { SimpleChange } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
    ExtensionDeploymentConfiguration,
    ServiceTagService,
    SpServiceTag,
} from '@streampipes/platform-services';
import { NEVER, Observable, of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { SpDeploymentSettingsComponent } from './deployment-settings.component';

function tag(value: string): SpServiceTag {
    return SpServiceTag.fromData({ prefix: 'CUSTOM', value } as SpServiceTag);
}

describe('SpDeploymentSettingsComponent', () => {
    let loadCount: number;

    function create(
        selected: SpServiceTag[],
        loaded: SpServiceTag[],
        response: Observable<SpServiceTag[]> = of(loaded),
    ): SpDeploymentSettingsComponent {
        loadCount = 0;
        TestBed.configureTestingModule({
            providers: [
                {
                    provide: ServiceTagService,
                    useValue: {
                        getCustomServiceTags: () => {
                            loadCount++;
                            return response;
                        },
                    },
                },
            ],
        });
        const component = TestBed.runInInjectionContext(
            () => new SpDeploymentSettingsComponent(),
        );
        configure(component, selected);
        return component;
    }

    function configure(
        component: SpDeploymentSettingsComponent,
        selected: SpServiceTag[],
    ): void {
        const previous = component.deploymentConfiguration;
        component.deploymentConfiguration =
            new ExtensionDeploymentConfiguration();
        component.deploymentConfiguration.desiredServiceTags = selected;
        component.ngOnChanges({
            deploymentConfiguration: new SimpleChange(
                previous,
                component.deploymentConfiguration,
                previous === undefined,
            ),
        });
    }

    it('starts unrestricted and loads the tags of the running services', () => {
        const component = create([], [tag('edge')]);

        component.ngOnInit();

        expect(component.deploymentMode).toBe('all');
        expect(component.selectableServiceTags).toEqual([tag('edge')]);
        expect(component.unavailableServiceTags).toEqual([]);
    });

    it('keeps a selected tag selectable while no service with it is running', () => {
        const component = create([tag('edge'), tag('plant-a')], [tag('edge')]);

        component.ngOnInit();

        expect(component.deploymentMode).toBe('filter');
        expect(component.unavailableServiceTagNames).toBe('plant-a');
        expect(
            component.selectableServiceTags.map(serviceTag => serviceTag.value),
        ).toEqual(['edge', 'plant-a']);
    });

    it('reports no tag as unavailable before the running tags are loaded', () => {
        const component = create([tag('edge')], [], NEVER);

        component.ngOnInit();

        expect(component.unavailableServiceTags).toEqual([]);
        expect(component.selectableServiceTags).toEqual([tag('edge')]);
    });

    it('uses the provided tags instead of loading them', () => {
        const component = create([], [tag('ignored')]);
        component.serviceTags = [tag('edge')];

        component.ngOnChanges({
            serviceTags: {
                currentValue: component.serviceTags,
                previousValue: undefined,
                firstChange: true,
                isFirstChange: () => true,
            },
        });
        component.ngOnInit();

        expect(loadCount).toBe(0);
        expect(component.selectableServiceTags).toEqual([tag('edge')]);
    });

    it('removes the restriction when switching back to any service', () => {
        const component = create([tag('edge')], [tag('edge')]);

        component.handleSelectionChange({ value: 'all' } as any);

        expect(component.deploymentConfiguration.desiredServiceTags).toEqual(
            [],
        );
    });

    it('shows the restriction of a configuration which replaces an unrestricted one', () => {
        const component = create([tag('edge')], [tag('edge')]);
        component.ngOnInit();
        component.deploymentMode = 'all';
        component.handleSelectionChange({ value: 'all' } as any);

        configure(component, [tag('edge')]);

        expect(component.deploymentMode).toBe('filter');
    });

    it('shows no restriction when an unrestricted configuration replaces a restricted one', () => {
        const component = create([], [tag('edge')]);
        component.ngOnInit();
        component.deploymentMode = 'filter';
        component.onServiceTagsChange([tag('edge')]);

        configure(component, []);

        expect(component.deploymentMode).toBe('all');
    });

    it('reports a restriction without tags as having no effect', () => {
        const component = create([tag('edge')], [tag('edge')]);
        component.ngOnInit();
        expect(component.hasDesiredServiceTags).toBe(true);

        component.onServiceTagsChange([]);

        expect(component.deploymentMode).toBe('filter');
        expect(component.hasDesiredServiceTags).toBe(false);
    });
});
