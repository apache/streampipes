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

import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideTranslateService } from '@ngx-translate/core';
import { LabelsService, SpLabel } from '@streampipes/platform-services';
import {
    DialogRef,
    DialogService,
    FeatureCardService,
    PanelType,
    SpAssetBrowserService,
    SpBreadcrumbService,
} from '@streampipes/shared-ui';
import { BehaviorSubject, of, Subject, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { SpConfigurationTabsService } from '../configuration-tabs.service';
import { SpEditLabelComponent } from './edit-label/edit-label.component';
import { SpLabelConfigurationComponent } from './label-configuration.component';

const existing = {
    _id: 'id',
    _rev: '1',
    label: 'Plant',
    description: 'Site',
    color: '#124abc',
};

describe('Label editor', () => {
    function setup(label?: SpLabel) {
        const saved = new Subject<SpLabel>();
        const service = {
            addLabel: vi.fn(() => saved),
            updateLabel: vi.fn(() => saved),
        };
        const dialog = { close: vi.fn(), disableClose: false };
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                { provide: LabelsService, useValue: service },
                { provide: DialogRef, useValue: dialog },
            ],
        });
        const fixture = TestBed.createComponent(SpEditLabelComponent);
        fixture.componentInstance.label = label;
        fixture.componentInstance.labels = signal([existing]);
        fixture.detectChanges();
        return {
            editor: fixture.componentInstance,
            service,
            dialog,
            saved,
            fixture,
        };
    }

    it('rejects blank and duplicate names and previews the trimmed draft', async () => {
        const { editor, service, fixture } = setup();
        for (const name of ['  ', ' plANT ']) {
            editor.draft.label = name;
            editor.saveLabel();
        }
        expect(service.addLabel).not.toHaveBeenCalled();
        await fixture.whenStable();
        const input = fixture.nativeElement.querySelector(
            '[data-cy="label-name"]',
        );
        input.value = ' Line ';
        input.dispatchEvent(new Event('input'));
        fixture.detectChanges();
        expect(
            fixture.nativeElement.querySelector('sp-label').textContent.trim(),
        ).toBe('Line');
        editor.saveLabel();
        editor.saveLabel();
        expect(service.addLabel).toHaveBeenCalledExactlyOnceWith(
            expect.objectContaining({ label: 'Line' }),
        );
    });

    it('allows editing a duplicate without renaming it, but checks new names', () => {
        const { editor, service } = setup(existing);
        editor.labels = signal([
            existing,
            { ...existing, _id: 'second', label: 'plant' },
            { ...existing, _id: 'third', label: 'Line' },
        ]);
        editor.draft.label = ' LINE ';
        editor.saveLabel();
        expect(service.updateLabel).not.toHaveBeenCalled();
        editor.draft.label = existing.label;
        editor.draft.description = 'Updated';
        editor.saveLabel();
        expect(service.updateLabel).toHaveBeenCalledExactlyOnceWith({
            ...existing,
            description: 'Updated',
        });
    });

    it('checks names added by other tabs while the editor is open', () => {
        const { editor, service } = setup();
        const labels = signal<SpLabel[]>([]);
        editor.labels = labels;
        editor.draft.label = 'Plant';
        expect(editor.duplicate).toBe(false);
        labels.set([existing]);
        editor.saveLabel();
        expect(service.addLabel).not.toHaveBeenCalled();
    });

    it('shows RGBA in hex and preserves the exact stored color on an unrelated edit', () => {
        const label = { ...existing, color: 'rgba(100, 52, 200, 0.4)' };
        const { editor, service } = setup(label);
        expect(editor.hex).toBe('#6434c866');
        editor.saveLabel();
        expect(service.updateLabel).toHaveBeenCalledWith(label);
    });

    it('only previews and saves complete hex colors, including alpha', () => {
        const { editor, service } = setup(existing);
        editor.updateColor('#12zz34');
        editor.saveLabel();
        expect(service.updateLabel).not.toHaveBeenCalled();
        expect(editor.draft.color).toBe(existing.color);
        editor.updateColor('113355');
        expect(editor.draft.color).toBe('#113355');
        editor.updateColor('#11335580');
        editor.saveLabel();
        expect(service.updateLabel).toHaveBeenCalledWith({
            ...existing,
            color: '#11335580',
        });
    });

    it('keeps the original and the revision intact and allows retry after failure', () => {
        const { editor, service, dialog, saved } = setup(existing);
        editor.draft.description = ' New ';
        editor.saveLabel();
        expect(service.updateLabel).toHaveBeenCalledWith({
            ...existing,
            description: 'New',
        });
        expect(existing.description).toBe('Site');
        expect(dialog.disableClose).toBe(true);
        saved.error(new Error('offline'));
        expect(dialog.close).not.toHaveBeenCalled();
        expect(dialog.disableClose).toBe(false);
        expect(editor.saving()).toBe(false);
        expect(editor.failed()).toBe(true);
        expect(editor.draft.description).toBe(' New ');
    });
});

describe('Label configuration', () => {
    const catalog = {
        labels: [existing],
        assets: [],
        sites: [],
        assetLinks: [],
    };

    function setup() {
        const service = {
            getAllLabels: vi.fn(() => of([existing])),
            extractLabelIds: LabelsService.prototype.extractLabelIds,
            getLabelsInUse: vi.fn(() => of<string[]>([])),
            deleteLabel: vi.fn(() => of(null)),
        };
        const dialog = {
            open: vi.fn(() => ({ afterClosed: () => of('confirm') })),
        };
        const loadFailed = signal(false);
        const loadAssetData = vi.fn();
        const assetData$ = new BehaviorSubject({
            ...catalog,
            assets: [] as { labelIds: string[] }[],
        });
        const refreshBrowserAssetData = vi.fn();
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                { provide: LabelsService, useValue: service },
                {
                    provide: SpAssetBrowserService,
                    useValue: {
                        refreshBrowserAssetData,
                        assetData$,
                        loadFailed,
                        loadAssetData,
                    },
                },
                {
                    provide: SpBreadcrumbService,
                    useValue: { updateBreadcrumb: vi.fn() },
                },
                {
                    provide: SpConfigurationTabsService,
                    useValue: { getTabTitle: () => 'Labels' },
                },
                { provide: MatDialog, useValue: dialog },
                { provide: DialogService, useValue: dialog },
                { provide: FeatureCardService, useValue: {} },
            ],
        });
        const page = TestBed.createComponent(
            SpLabelConfigurationComponent,
        ).componentInstance;
        page.ngOnInit();
        return {
            page,
            service,
            dialog,
            refreshBrowserAssetData,
            assetData$,
            loadFailed,
            loadAssetData,
        };
    }

    it('uses the standard dialog and passes the unfiltered list to the editor', () => {
        const { page, dialog } = setup();
        page.editLabel(existing);
        expect(dialog.open).toHaveBeenCalledWith(
            SpEditLabelComponent,
            expect.objectContaining({
                panelType: PanelType.STANDARD_PANEL,
                data: { label: existing, labels: page.labels.asReadonly() },
            }),
        );
    });

    it('checks asset assignments again after confirmation', () => {
        const { page, service, dialog } = setup();
        service.getLabelsInUse.mockReturnValue(of([existing._id]));
        page.deleteLabel(existing);
        expect(dialog.open).toHaveBeenCalledOnce();
        expect(service.deleteLabel).not.toHaveBeenCalled();
        expect(page.error()).toBe('assigned');
        expect(page.busy()).toBe(false);
    });

    it('allows browsing but prevents deletion when usage is unavailable', () => {
        const { page, service, dialog, loadFailed } = setup();
        service.getLabelsInUse.mockReturnValue(
            throwError(() => new Error('offline')),
        );
        loadFailed.set(true);
        TestBed.tick();
        expect(page.error()).toBe('usage');
        expect(page.dataSource.data).toEqual([existing]);
        page.deleteLabel(existing);
        expect(dialog.open).not.toHaveBeenCalled();
    });

    it('updates assignments from other tabs and refreshes locally on demand', () => {
        const {
            page,
            service,
            assetData$,
            loadAssetData,
            refreshBrowserAssetData,
        } = setup();
        assetData$.next({ ...catalog, assets: [{ labelIds: ['id'] }] });
        expect(page.inUse()?.has('id')).toBe(true);
        assetData$.next(catalog);
        expect(page.inUse()?.has('id')).toBe(false);
        page.reloadLabels();
        expect(loadAssetData).toHaveBeenCalledOnce();
        expect(page.busy()).toBe(true);
        assetData$.next({
            ...catalog,
            labels: [{ ...existing, label: 'Updated' }],
        });
        expect(page.busy()).toBe(false);
        expect(page.dataSource.data[0].label).toBe('Updated');
        expect(refreshBrowserAssetData).not.toHaveBeenCalled();
        expect(service.getLabelsInUse).not.toHaveBeenCalled();
        expect(service.getAllLabels).not.toHaveBeenCalled();
    });

    it('refreshes both the list and the asset context on deletion', () => {
        const { page, service, refreshBrowserAssetData, assetData$ } = setup();
        page.deleteLabel(existing);
        expect(service.deleteLabel).toHaveBeenCalledWith('id', '1');
        expect(service.getAllLabels).not.toHaveBeenCalled();
        expect(service.getLabelsInUse).toHaveBeenCalledOnce();
        assetData$.next({ ...catalog, labels: [] });
        expect(page.dataSource.data).toEqual([]);
        expect(page.busy()).toBe(false);
        expect(refreshBrowserAssetData).toHaveBeenCalledOnce();
    });
});
