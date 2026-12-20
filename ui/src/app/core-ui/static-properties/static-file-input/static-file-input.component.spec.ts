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

import { HttpEvent, HttpEventType, HttpResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { UntypedFormGroup } from '@angular/forms';
import { MatDialog } from '@angular/material/dialog';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import {
    FileMetadata,
    FilesService,
    FileStaticProperty,
} from '@streampipes/platform-services';
import { of, Subject } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { StaticPropertyUtilService } from '../static-property-util.service';
import { StaticFileInputComponent } from './static-file-input.component';

function fileList(files: File[]): FileList {
    return Object.assign(files, {
        item: (index: number) => files[index] ?? null,
    });
}

function metadata(filename: string): FileMetadata {
    return Object.assign(new FileMetadata(), { filename });
}

describe('StaticFileInputComponent', () => {
    let fixture: ComponentFixture<StaticFileInputComponent>;
    let component: StaticFileInputComponent;
    let initialMetadata: Subject<FileMetadata[]>;
    let uploadEvents: Subject<HttpEvent<{ filename: string }>>;
    let getFileMetadata: ReturnType<typeof vi.fn>;
    let getAllFilenames: ReturnType<typeof vi.fn>;
    let uploadFile: ReturnType<typeof vi.fn>;
    let openRenameDialog: ReturnType<typeof vi.fn>;

    beforeEach(() => {
        initialMetadata = new Subject();
        uploadEvents = new Subject();
        getFileMetadata = vi.fn(() => of<FileMetadata[]>([]));
        getFileMetadata.mockReturnValueOnce(initialMetadata.asObservable());
        getAllFilenames = vi.fn(() => of<string[]>([]));
        uploadFile = vi.fn(() => uploadEvents.asObservable());
        openRenameDialog = vi.fn();
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                {
                    provide: FilesService,
                    useValue: { getFileMetadata, getAllFilenames, uploadFile },
                },
                { provide: MatDialog, useValue: { open: openRenameDialog } },
                { provide: StaticPropertyUtilService, useValue: {} },
            ],
        });
        fixture = TestBed.createComponent(StaticFileInputComponent);
        component = fixture.componentInstance;
        component.staticProperty = Object.assign(new FileStaticProperty(), {
            internalName: 'source-file',
            label: '',
            locationPath: '',
            requiredFiletypes: ['csv'],
            optional: false,
        });
        component.parentForm = new UntypedFormGroup({});
        component.fieldName = 'source-file';
    });

    function initialize(files: FileMetadata[] = []) {
        fixture.detectChanges();
        initialMetadata.next(files);
        initialMetadata.complete();
        fixture.detectChanges();
    }

    const root = () => fixture.nativeElement as HTMLElement;
    const uploadButton = () =>
        root().querySelector<HTMLButtonElement>(
            '[data-cy="static-file-upload-button"]',
        );
    function drop(files: File[]) {
        const event = new Event('drop', { bubbles: true, cancelable: true });
        Object.defineProperty(event, 'dataTransfer', {
            value: { files: fileList(files) },
        });
        root().querySelector('sp-file-drop').dispatchEvent(event);
        fixture.detectChanges();
    }

    it.each(['adapter', 'pipeline element'])(
        'selects and uploads a dropped file for a %s configuration',
        async context => {
            component.adapterId =
                context === 'adapter' ? 'adapter-id' : undefined;
            initialize();
            expect(uploadButton().disabled).toBe(true);
            expect(component.parentForm.valid).toBe(false);
            const file = new File(['timestamp,value\n1,2'], 'events.csv', {
                type: 'text/csv',
            });
            drop([file]);
            expect(component.selectedUploadFile).toBe(file);
            expect(root().textContent).toContain('events.csv');
            expect(uploadButton().disabled).toBe(false);
            // Selecting a local file does not configure the property until upload completes.
            expect(component.parentForm.valid).toBe(false);
            uploadButton().click();
            expect(uploadFile).toHaveBeenCalledWith(file);
            uploadEvents.next({
                type: HttpEventType.UploadProgress,
                loaded: 25,
                total: 100,
            });
            fixture.detectChanges();
            expect(
                root()
                    .querySelector('mat-progress-bar')
                    .getAttribute('aria-valuenow'),
            ).toBe('25');
            const uploaded = metadata('events.csv');
            getFileMetadata.mockReturnValueOnce(of([uploaded]));
            const configured = vi.fn();
            component.completedConfigurationsEmitter.subscribe(configured);
            uploadEvents.next(
                new HttpResponse({ body: { filename: 'events.csv' } }),
            );
            fixture.detectChanges();
            await fixture.whenStable();
            fixture.detectChanges();
            expect(component.staticProperty.locationPath).toBe('events.csv');
            expect(component.parentForm.controls['source-file'].value).toBe(
                uploaded,
            );
            expect(component.parentForm.valid).toBe(true);
            expect(component.chooseExistingFileControl.value).toBe(true);
            expect(configured).toHaveBeenCalledWith({
                staticPropertyInternalName: 'source-file',
                configured: true,
            });
            expect(
                root().querySelector<HTMLInputElement>(
                    '[data-cy="file-input-file-name"]',
                ).value,
            ).toBe('events.csv');
        },
    );

    it('preserves existing file selection and switching to upload mode', async () => {
        const existing = metadata('existing.csv');
        component.staticProperty.locationPath = 'existing.csv';
        initialize([existing]);
        await fixture.whenStable();
        fixture.detectChanges();
        expect(getFileMetadata).toHaveBeenCalledWith(['csv']);
        expect(component.selectedFile).toBe(existing);
        expect(component.staticProperty.locationPath).toBe('existing.csv');
        expect(root().querySelector('sp-file-drop')).toBeNull();
        expect(
            root().querySelector<HTMLInputElement>(
                '[data-cy="file-input-file-name"]',
            ).value,
        ).toBe('existing.csv');
        component.chooseExistingFileControl.setValue(false);
        fixture.detectChanges();
        expect(root().querySelector('sp-file-drop')).not.toBeNull();
        expect(uploadFile).not.toHaveBeenCalled();
    });

    it('normalizes required file types for the picker and rejects unsupported or multiple drops', () => {
        component.staticProperty.requiredFiletypes = ['csv', '.json'];
        initialize();
        expect(
            root().querySelector<HTMLInputElement>(
                '[data-cy="static-file-upload-input"]',
            ).accept,
        ).toBe('.csv,.json');
        drop([new File(['text'], 'notes.txt')]);
        drop([new File(['a'], 'a.csv'), new File(['b'], 'b.csv')]);
        expect(component.selectedUploadFile).toBeUndefined();
        expect(uploadButton().disabled).toBe(true);
        drop([new File(['{}'], 'data.json')]);
        expect(component.fileName).toBe('data.json');
    });

    it('interpolates the supported file types in the translated dropzone hint', async () => {
        const translate = TestBed.inject(TranslateService);
        translate.setTranslation('en', {
            'Supported file types: {{types}}':
                'Supported file types: {{types}}',
        });
        translate.use('en');
        component.staticProperty.requiredFiletypes = ['csv', 'json', 'xml'];
        initialize();
        await fixture.whenStable();
        fixture.detectChanges();

        expect(
            root().querySelector('.drop-description').textContent.trim(),
        ).toBe('Supported file types: .csv,.json,.xml');
    });

    it('supports optional file properties without a file type restriction', () => {
        component.staticProperty.requiredFiletypes = undefined;
        component.staticProperty.optional = true;
        initialize();
        expect(component.acceptedFileTypes).toBe('');
        expect(component.parentForm.valid).toBe(true);
        drop([new File(['file'], 'model.bin')]);
        expect(component.fileName).toBe('model.bin');
    });

    it('keeps duplicate-name detection and renames the selected file before uploading', () => {
        initialize();
        const file = new File(['timestamp,value\n1,2'], 'events.csv', {
            type: 'text/csv',
            lastModified: 1234,
        });
        drop([file]);
        getAllFilenames.mockReturnValueOnce(of(['events.csv']));
        openRenameDialog.mockReturnValue({
            afterClosed: () => of('renamed.csv'),
        });
        uploadButton().click();
        fixture.detectChanges();
        expect(openRenameDialog).toHaveBeenCalledOnce();
        expect(uploadFile).not.toHaveBeenCalled();
        expect(component.selectedUploadFile.name).toBe('renamed.csv');
        expect(component.selectedUploadFile.type).toBe('text/csv');
        expect(component.selectedUploadFile.lastModified).toBe(1234);
        expect(root().textContent).toContain('renamed.csv');
        uploadButton().click();
        expect(uploadFile).toHaveBeenCalledWith(component.selectedUploadFile);
    });

    it('ignores picker cancellation without losing the selected file', () => {
        initialize();
        const file = new File(['csv'], 'events.csv');
        component.handleFileInput(fileList([file]));
        component.handleFileInput(fileList([]));
        expect(component.selectedUploadFile).toBe(file);
        expect(component.fileName).toBe('events.csv');
    });
});
