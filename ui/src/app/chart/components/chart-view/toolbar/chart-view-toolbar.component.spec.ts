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
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { CurrentUserService } from '@streampipes/shared-ui';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ChartViewToolbarComponent } from './chart-view-toolbar.component';

describe('ChartViewToolbarComponent', () => {
    let fixture: ComponentFixture<ChartViewToolbarComponent>;

    function openOptions() {
        fixture.nativeElement
            .querySelector('[data-cy="options-chart"]')
            .click();
        fixture.detectChanges();
        return TestBed.inject(OverlayContainer).getContainerElement();
    }

    beforeEach(() => {
        TestBed.configureTestingModule({
            imports: [ChartViewToolbarComponent],
            providers: [
                provideTranslateService(),
                {
                    provide: CurrentUserService,
                    useValue: {
                        getCurrentUser: () => ({}),
                        hasRole: () => false,
                    },
                },
            ],
        });
        fixture = TestBed.createComponent(ChartViewToolbarComponent);
        fixture.componentInstance.timeRangeVisible = false;
        fixture.componentRef.setInput('editMode', false);
        fixture.componentRef.setInput('configuredWidget', {
            elementId: 'chart',
        });
    });

    it('offers editing only inside the options menu in view mode', () => {
        const edit = vi.fn();
        fixture.componentInstance.editDataViewEmitter.subscribe(edit);
        fixture.componentRef.setInput('hasDataExplorerWritePrivileges', true);
        fixture.componentRef.setInput('canEditChart', true);
        fixture.detectChanges();

        expect(fixture.nativeElement.textContent).not.toContain('Edit chart');
        const menu = openOptions();
        menu.querySelector<HTMLButtonElement>(
            '[data-cy="options-edit-chart"]',
        ).click();
        expect(edit).toHaveBeenCalledOnce();
    });

    it('omits the edit action for non-editable charts even with write privileges', () => {
        fixture.componentRef.setInput('hasDataExplorerWritePrivileges', true);
        fixture.componentRef.setInput('canEditChart', false);
        fixture.detectChanges();

        const menu = openOptions();
        expect(menu.textContent).toContain('Delete Chart');
        expect(menu.querySelector('[data-cy="options-edit-chart"]')).toBeNull();
    });
});
