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
import { ChartService, Dashboard } from '@streampipes/platform-services';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ChartRegistry } from '../../../../chart-shared/registry/chart-registry.service';
import { DashboardGridViewComponent } from './dashboard-grid-view.component';

// These tests inspect the options supplied to GridStack without mounting its browser renderer.
vi.mock('gridstack/dist/angular', () => ({
    GridstackComponent: class {},
    GridstackItemComponent: class {},
}));

describe('Dashboard grid spacing', () => {
    let grid: DashboardGridViewComponent;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [
                { provide: ChartService, useValue: {} },
                { provide: ChartRegistry, useValue: {} },
            ],
        });
        grid = TestBed.runInInjectionContext(
            () => new DashboardGridViewComponent(),
        );
        grid.dashboard = {
            widgets: [],
            gridColumns: 8,
            dashboardGeneralSettings: { gridRowHeightPx: 110 },
        } as Dashboard;
    });

    it.each([false, true])(
        'uses the same page spacing with edit mode %s',
        editMode => {
            grid.pageGrid = true;
            grid.editMode = editMode;
            grid.ngOnInit();
            expect(grid.gridOptions).toMatchObject({
                margin: 4,
                column: 8,
                cellHeight: 110,
                disableDrag: !editMode,
                disableResize: !editMode,
            });
        },
    );

    it.each([false, true])(
        'retains compact spacing outside the page with kiosk mode %s',
        kioskMode => {
            grid.kioskMode = kioskMode;
            grid.ngOnInit();
            expect(grid.gridOptions.margin).toBe(2);
        },
    );
});
