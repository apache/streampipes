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

import { Provider } from '@angular/core';
import { _ } from '@ngx-translate/core';
import {
    SpConfigurationSection,
    provideConfigurationSection,
} from '@streampipes/shared-ui';

const CORE_CONFIGURATION_SECTIONS: SpConfigurationSection[] = [
    {
        itemId: 'general',
        itemTitle: _('General'),
        itemIcon: 'tune',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./general-configuration/general-configuration.component').then(
                m => m.GeneralConfigurationComponent,
            ),
        order: 100,
    },
    {
        itemId: 'export',
        itemTitle: _('Export/Import'),
        itemIcon: 'import_export',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./export/data-export-import.component').then(
                m => m.SpDataExportImportComponent,
            ),
        order: 200,
    },
    {
        itemId: 'extensions-installation',
        itemTitle: _('Extensions'),
        itemIcon: 'extension',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./extensions-installation/extensions-installation.component').then(
                m => m.SpExtensionsInstallationComponent,
            ),
        order: 300,
    },
    {
        itemId: 'extensions-services',
        itemTitle: _('Extension Services'),
        itemIcon: 'dns',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./extensions-service-management/extensions-service-management.component').then(
                m => m.ExtensionsServiceManagementComponent,
            ),
        order: 400,
    },
    {
        itemId: 'files',
        itemTitle: _('Files'),
        itemIcon: 'folder',
        roles: ['PRIVILEGE_WRITE_FILES'],
        loadComponent: () =>
            import('./files/files.component').then(m => m.FilesComponent),
        order: 500,
    },
    {
        itemId: 'labels',
        itemTitle: _('Labels'),
        itemIcon: 'label',
        roles: ['PRIVILEGE_WRITE_LABELS'],
        loadComponent: () =>
            import('./label-configuration/label-configuration.component').then(
                m => m.SpLabelConfigurationComponent,
            ),
        order: 600,
    },
    {
        itemId: 'email',
        itemTitle: _('Mail'),
        itemIcon: 'mail',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./email-configuration/email-configuration.component').then(
                m => m.EmailConfigurationComponent,
            ),
        order: 700,
    },
    {
        itemId: 'audit-log',
        itemTitle: _('Audit Log'),
        itemIcon: 'history',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./audit-log/audit-log.component').then(
                m => m.AuditLogComponent,
            ),
        order: 850,
    },
    {
        itemId: 'security',
        itemTitle: _('Security'),
        itemIcon: 'security',
        roles: ['ROLE_ADMIN'],
        loadComponent: () =>
            import('./security-configuration/security-configuration.component').then(
                m => m.SecurityConfigurationComponent,
            ),
        order: 900,
    },
    {
        itemId: 'sites',
        itemTitle: _('Sites'),
        itemIcon: 'location_on',
        roles: ['PRIVILEGE_WRITE_ASSETS'],
        loadComponent: () =>
            import('./sites-configuration/sites-configuration.component').then(
                m => m.SitesConfigurationComponent,
            ),
        order: 1000,
    },
];

export const CONFIGURATION_SECTION_PROVIDERS: Provider[] =
    CORE_CONFIGURATION_SECTIONS.map(section =>
        provideConfigurationSection(section),
    );
