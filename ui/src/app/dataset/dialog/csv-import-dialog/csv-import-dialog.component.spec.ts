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
import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import {
    CsvRuntimeType,
    DataType,
    DatalakeRestService,
    EventSchema,
} from '@streampipes/platform-services';
import { DialogRef } from '@streampipes/shared-ui';
import { beforeEach, describe, expect, it } from 'vitest';
import { CsvImportDialogComponent } from './csv-import-dialog.component';

interface CsvImportTypeMappings {
    toSupportedColumnType(type: string): CsvRuntimeType;
    toRuntimeType(type: string): string;
    fromRuntimeType(type: string): CsvRuntimeType;
}

describe('CsvImportDialogComponent type mappings', () => {
    const component = Object.create(
        CsvImportDialogComponent.prototype,
    ) as CsvImportTypeMappings;
    const runtimeTypes: Array<[CsvRuntimeType, string]> = [
        ['STRING', DataType.STRING],
        ['BOOLEAN', DataType.BOOLEAN],
        ['INTEGER', DataType.INTEGER],
        ['LONG', DataType.LONG],
        ['FLOAT', DataType.FLOAT],
        ['DOUBLE', DataType.DOUBLE],
    ];

    it('preserves every supported CSV type for existing datasets', () => {
        runtimeTypes.forEach(([csvType]) => {
            expect(component.toSupportedColumnType(csvType)).toBe(csvType);
        });
    });

    it('maps every supported CSV type in both directions', () => {
        runtimeTypes.forEach(([csvType, xsdType]) => {
            expect(component.toRuntimeType(csvType)).toBe(xsdType);
            expect(component.fromRuntimeType(xsdType)).toBe(csvType);
        });
    });
});

describe('CsvImportDialogComponent file selection', () => {
    let component: CsvImportDialogComponent;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [
                provideTranslateService(),
                { provide: DialogRef, useValue: {} },
                { provide: DatalakeRestService, useValue: {} },
            ],
        });
        component = TestBed.runInInjectionContext(
            () => new CsvImportDialogComponent(),
        );
    });

    it('enables configuration after selecting a file and target', () => {
        const file = new File(['timestamp,value\n1,2'], 'events.csv');
        component.targetForm.controls.newMeasurementName.setValue('events');
        component.selectFile(file);
        expect(component.selectedFile()).toBe(file);
        expect(component.fileName()).toBe('events.csv');
        expect(component.canProceedToConfiguration()).toBe(true);
    });

    it('resets the previous upload and preview when replacing a picked file by dropping', () => {
        const oldFile = new File(['old'], 'old.csv');
        component.onFileSelected({
            target: { files: [oldFile] },
        } as unknown as Event);
        expect(component.selectedFile()).toBe(oldFile);
        component.uploadId.set('previous-upload');
        component.timestampFormat.set('yyyy-MM-dd');
        component.previewResult.set({
            headers: ['value'],
            previewRows: [['old']],
            columns: [],
            guessedEventSchema: new EventSchema(),
            timestampCandidates: [],
            totalRows: 1,
            valid: true,
            validationMessages: [],
        });

        const file = new File(['new'], 'new.csv', { type: 'text/csv' });
        component.selectFile(file);

        expect(component.selectedFile()).toBe(file);
        expect(component.uploadId()).toBeUndefined();
        expect(component.previewResult()).toBeUndefined();
        expect(component.timestampFormat()).toBe('');
    });

    it('preserves the selection when file selection is cancelled', () => {
        const file = new File(['data'], 'events.csv');
        component.selectFile(file);
        component.onFileSelected({ target: { files: [] } } as unknown as Event);
        expect(component.selectedFile()).toBe(file);
    });
});
