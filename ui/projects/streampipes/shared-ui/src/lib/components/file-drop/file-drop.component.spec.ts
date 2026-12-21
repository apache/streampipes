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

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { FileDropComponent } from './file-drop.component';

describe('FileDropComponent', () => {
    let fixture: ComponentFixture<FileDropComponent>;
    let element: HTMLElement;

    beforeEach(() => {
        fixture = TestBed.createComponent(FileDropComponent);
        fixture.componentRef.setInput('label', 'Drop files here');
        fixture.componentRef.setInput('browseLabel', 'Browse files');
        element = fixture.nativeElement;
        fixture.detectChanges();
    });

    function drop(files: File[]) {
        const fileList = Object.assign(files, {
            item: (index: number) => files[index] ?? null,
        });
        const event = new Event('drop', { bubbles: true, cancelable: true });
        Object.defineProperty(event, 'dataTransfer', {
            value: { files: fileList },
        });
        element.dispatchEvent(event);
        fixture.detectChanges();
        return { event, fileList };
    }

    it('accepts multiple files of any type by default and prevents browser navigation', () => {
        const received = vi.fn();
        fixture.componentInstance.filesDropped.subscribe(received);
        const { event, fileList } = drop([
            new File(['csv'], 'events.csv'),
            new File(['text'], 'notes.txt'),
        ]);
        expect(received).toHaveBeenCalledWith(fileList);
        expect(event.defaultPrevented).toBe(true);
    });

    it('opens the picker from the browse button and emits the chosen files', () => {
        fixture.componentRef.setInput('accept', '.csv,text/csv');
        fixture.componentRef.setInput('multiple', true);
        fixture.componentRef.setInput('fileInputDataCy', 'upload-input');
        fixture.detectChanges();
        const input = element.querySelector('input');
        const openPicker = vi
            .spyOn(input, 'click')
            .mockImplementation(() => {});
        element.querySelector('button').click();
        expect(openPicker).toHaveBeenCalledOnce();
        expect(input.accept).toBe('.csv,text/csv');
        expect(input.multiple).toBe(true);
        expect(input.dataset.cy).toBe('upload-input');

        const files = [new File(['csv'], 'events.csv')];
        const fileList = Object.assign(files, {
            item: (index: number) => files[index] ?? null,
        });
        Object.defineProperty(input, 'files', { value: fileList });
        const received = vi.fn();
        fixture.componentInstance.filesSelected.subscribe(received);
        input.dispatchEvent(new Event('change', { bubbles: true }));
        expect(received).toHaveBeenCalledWith(fileList);
    });

    it('accepts CSV extensions regardless of case and CSV MIME types', () => {
        fixture.componentRef.setInput('accept', '.csv,text/csv');
        const received = vi.fn();
        fixture.componentInstance.filesDropped.subscribe(received);
        drop([new File(['csv'], 'events.CSV')]);
        drop([new File(['csv'], 'events', { type: 'text/csv' })]);
        expect(received).toHaveBeenCalledTimes(2);
    });

    it('ignores empty drops and files outside the accepted types', () => {
        fixture.componentRef.setInput('accept', '.csv,text/csv');
        const received = vi.fn();
        fixture.componentInstance.filesDropped.subscribe(received);
        drop([]);
        drop([new File(['text'], 'notes.txt')]);
        expect(received).not.toHaveBeenCalled();
    });

    it('keeps feedback within the area and clears it after leaving or dropping', () => {
        const child = element.appendChild(document.createElement('span'));
        element.dispatchEvent(
            new Event('dragover', { bubbles: true, cancelable: true }),
        );
        fixture.detectChanges();
        expect(element.classList.contains('file-drag-active')).toBe(true);
        const leave = new Event('dragleave');
        Object.defineProperty(leave, 'relatedTarget', { value: child });
        element.dispatchEvent(leave);
        fixture.detectChanges();
        expect(element.classList.contains('file-drag-active')).toBe(true);
        element.dispatchEvent(new Event('dragleave'));
        fixture.detectChanges();
        expect(element.classList.contains('file-drag-active')).toBe(false);
        element.dispatchEvent(new Event('dragover'));
        drop([]);
        expect(element.classList.contains('file-drag-active')).toBe(false);
    });
});
