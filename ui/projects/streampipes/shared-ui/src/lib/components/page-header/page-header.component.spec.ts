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
import { Router, provideRouter } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { describe, expect, it, vi } from 'vitest';
import { SpPageHeaderComponent } from './page-header.component';
import { SpBreadcrumbService } from '../../services/breadcrumb.service';

describe('SpPageHeaderComponent navigation', () => {
    function setup() {
        TestBed.configureTestingModule({
            providers: [provideRouter([]), provideTranslateService()],
        });
        const navigate = vi
            .spyOn(TestBed.inject(Router), 'navigate')
            .mockResolvedValue(true);
        const breadcrumbs = TestBed.inject(SpBreadcrumbService);
        const fixture = TestBed.createComponent(SpPageHeaderComponent);
        fixture.componentRef.setInput('title', 'Overview');
        fixture.componentRef.setInput('icon', 'factory');
        const host = fixture.nativeElement as HTMLElement;
        return { fixture, host, navigate, breadcrumbs };
    }
    const root = { label: 'Plants', link: ['insights'] };
    const plant = { label: 'Machine_90311', link: ['insights', 'plant'] };
    const current = { label: 'OEE' };

    it('keeps overview headers independent of earlier breadcrumbs', () => {
        const { fixture, host, breadcrumbs } = setup();
        breadcrumbs.updateBreadcrumb([root, plant, current]);
        fixture.detectChanges();
        expect(host.querySelector('nav,button')).toBeNull();
        expect(host.querySelector('.page-header__icon')).toBeTruthy();
    });

    it('keeps the view icon next to a single back action on a detail page', () => {
        const { fixture, host, navigate } = setup();
        fixture.componentRef.setInput('backLinkTarget', root.link);
        fixture.detectChanges();
        expect(host.querySelector('nav')).toBeNull();
        expect(host.querySelector('.page-header__icon').textContent).toContain(
            'factory',
        );
        expect(host.querySelectorAll('button')).toHaveLength(1);
        host.querySelector('button').click();
        expect(navigate).toHaveBeenCalledWith(root.link);
    });

    it('uses the current navigation state at click time', () => {
        const { fixture, host, breadcrumbs, navigate } = setup();
        let range = 'today';
        fixture.componentRef.setInput('useBreadcrumb', true);
        fixture.componentRef.setInput('backLinkExtras', () => ({
            queryParams: { range },
        }));
        breadcrumbs.updateBreadcrumb([root, plant, current]);
        fixture.detectChanges();
        range = 'yesterday';
        host.querySelector('button').click();
        expect(navigate).toHaveBeenCalledWith(plant.link, {
            queryParams: { range },
        });
    });

    it('uses the nearest linked parent for Back without rendering a trail', () => {
        const { fixture, host, breadcrumbs, navigate } = setup();
        fixture.componentRef.setInput('useBreadcrumb', true);
        fixture.detectChanges();
        expect(host.querySelector('button')).toBeNull();
        breadcrumbs.updateBreadcrumb([
            root,
            plant,
            { label: 'Unlinked' },
            current,
        ]);
        fixture.detectChanges();
        expect(host.querySelector('nav')).toBeNull();
        expect(host.querySelectorAll('button')).toHaveLength(1);
        expect(host.textContent).not.toContain(plant.label);
        const back = host.querySelector<HTMLButtonElement>(
            '[data-cy="page-header-back"]',
        );
        expect(back.getAttribute('aria-label')).toContain(plant.label);
        back.click();
        expect(navigate).toHaveBeenCalledWith(plant.link);
        breadcrumbs.updateBreadcrumb([root, plant]);
        fixture.detectChanges();
        expect(back.getAttribute('aria-label')).toContain(root.label);
        back.click();
        expect(navigate).toHaveBeenLastCalledWith(root.link);
    });
});
