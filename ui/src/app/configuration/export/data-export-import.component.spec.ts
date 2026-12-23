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
import {
    AssetManagementService,
    GenericStorageService,
    LabelsService,
    OverviewExport,
} from '@streampipes/platform-services';
import { DialogService, SpBreadcrumbService } from '@streampipes/shared-ui';
import { TranslateService } from '@ngx-translate/core';
import { of } from 'rxjs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SpConfigurationTabsService } from '../configuration-tabs.service';
import { SpDataExportImportComponent } from './data-export-import.component';
import { DataExportService } from './data-export.service';

function setupComponent(overview: OverviewExport) {
    const getOverviewExport = vi.fn(() => of(overview));

    TestBed.configureTestingModule({
        providers: [
            {
                provide: SpBreadcrumbService,
                useValue: { updateBreadcrumb: vi.fn() },
            },
            {
                provide: AssetManagementService,
                useValue: { getAllAssets: vi.fn(() => of([])) },
            },
            { provide: GenericStorageService, useValue: {} },
            { provide: LabelsService, useValue: {} },
            { provide: DialogService, useValue: {} },
            {
                provide: SpConfigurationTabsService,
                useValue: { getTabTitle: vi.fn(() => 'Export/Import') },
            },
            {
                provide: TranslateService,
                useValue: { instant: vi.fn((key: string) => key) },
            },
            { provide: DataExportService, useValue: { getOverviewExport } },
        ],
    });

    const component = TestBed.runInInjectionContext(
        () => new SpDataExportImportComponent(),
    );
    return { component, getOverviewExport };
}

describe('SpDataExportImportComponent overview export', () => {
    afterEach(() => {
        vi.useRealTimers();
        vi.restoreAllMocks();
        TestBed.resetTestingModule();
    });

    it('requests overview without adapter config by default and revokes the object URL after a delay', () => {
        vi.useFakeTimers();
        const overview = Object.assign(new OverviewExport(), {
            generatedAt: 1766468467123,
            generatedAtFormatted: '2025-12-23T05:41:07.123Z',
            adapters: [],
            pipelines: [],
            dashboards: [],
            charts: [],
        });
        const { component, getOverviewExport } = setupComponent(overview);
        const createObjectURL = vi
            .spyOn(window.URL, 'createObjectURL')
            .mockReturnValue('blob:overview');
        const revokeObjectURL = vi
            .spyOn(window.URL, 'revokeObjectURL')
            .mockImplementation(() => {});
        const clickSpy = vi
            .spyOn(HTMLAnchorElement.prototype, 'click')
            .mockImplementation(() => {});

        expect(component.includeAdapterConfig).toBe(false);

        component.exportOverview();

        expect(getOverviewExport).toHaveBeenCalledWith(false);
        expect(createObjectURL).toHaveBeenCalledTimes(1);
        expect(clickSpy).toHaveBeenCalledTimes(1);
        expect(
            document.querySelector(
                'a[download="streampipes-overview-export.json"]',
            ),
        ).toBeNull();
        expect(revokeObjectURL).not.toHaveBeenCalled();

        vi.advanceTimersByTime(999);
        expect(revokeObjectURL).not.toHaveBeenCalled();

        vi.advanceTimersByTime(1);
        expect(revokeObjectURL).toHaveBeenCalledWith('blob:overview');
    });

    it('clears pending object URL revocation timers on destroy', () => {
        vi.useFakeTimers();
        const overview = Object.assign(new OverviewExport(), {
            generatedAt: 1766468467123,
            generatedAtFormatted: '2025-12-23T05:41:07.123Z',
            adapters: [],
            pipelines: [],
            dashboards: [],
            charts: [],
        });
        const { component } = setupComponent(overview);
        vi.spyOn(window.URL, 'createObjectURL').mockReturnValue(
            'blob:overview',
        );
        const revokeObjectURL = vi
            .spyOn(window.URL, 'revokeObjectURL')
            .mockImplementation(() => {});
        vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(
            () => {},
        );

        component.exportOverview();
        component.ngOnDestroy();

        vi.advanceTimersByTime(1000);
        expect(revokeObjectURL).not.toHaveBeenCalled();
    });

    it('passes includeAdapterConfig=true when enabled', () => {
        const overview = Object.assign(new OverviewExport(), {
            generatedAt: 1766468467123,
            generatedAtFormatted: '2025-12-23T05:41:07.123Z',
            adapters: [],
            pipelines: [],
            dashboards: [],
            charts: [],
        });
        const { component, getOverviewExport } = setupComponent(overview);
        vi.spyOn(window.URL, 'createObjectURL').mockReturnValue(
            'blob:overview',
        );
        vi.spyOn(window.URL, 'revokeObjectURL').mockImplementation(() => {});
        vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(
            () => {},
        );

        component.includeAdapterConfig = true;
        component.exportOverview();

        expect(getOverviewExport).toHaveBeenCalledWith(true);
    });
});
