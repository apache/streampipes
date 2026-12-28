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
import { UntypedFormBuilder } from '@angular/forms';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { GeneralConfigurationComponent } from './general-configuration.component';

describe('GeneralConfigurationComponent default roles', () => {
    function open(defaultUserRoles: string[] | null | undefined) {
        const component: GeneralConfigurationComponent = Object.create(
            GeneralConfigurationComponent.prototype,
        );
        const updateGeneralConfig = vi.fn(() => of({}));
        const config = {
            configured: true,
            appName: 'Old name',
            protocol: 'http',
            hostname: 'localhost',
            port: 80,
            linkSettings: {},
            defaultUserRoles,
        };
        Object.assign(component, {
            fb: new UntypedFormBuilder(),
            generalConfigService: {
                getGeneralConfig: () => of(config),
                updateGeneralConfig,
            },
            mailConfigService: { getMailConfig: () => of({}) },
            availableRolesService: { availableRoles$: of([]) },
            breadcrumbService: { updateBreadcrumb: vi.fn() },
            tabService: { getTabTitle: () => '' },
            systemNotificationService: { notifyChanged: vi.fn() },
        });
        component.ngOnInit();
        return { component, updateGeneralConfig };
    }

    it('keeps the saved roles when another setting is saved', () => {
        const roles = ['ROLE_ASSET_ADMIN', 'ROLE_DASHBOARD_USER'];
        const { component, updateGeneralConfig } = open(roles);

        component.parentForm.get('appName').setValue('New name');
        expect(component.parentForm.valid).toBe(true);
        component.updateConfig();

        expect(updateGeneralConfig).toHaveBeenCalledWith(
            expect.objectContaining({
                appName: 'New name',
                defaultUserRoles: roles,
            }),
        );
    });

    it.each([[undefined], [null], [[]]])(
        'starts with Pipeline User if the saved roles are %j',
        roles => {
            const { component } = open(roles);

            expect(component.parentForm.get('defaultUserRoles').value).toEqual([
                'ROLE_PIPELINE_USER',
            ]);
        },
    );
});
