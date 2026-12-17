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

import {
    ChangeDetectionStrategy,
    Component,
    computed,
    input,
    output,
    signal,
} from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';

@Component({
    selector: 'sp-file-drop',
    templateUrl: './file-drop.component.html',
    imports: [MatButton, MatIcon],
    styleUrls: ['./file-drop.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
    host: {
        '[class.file-drag-active]': 'dragActive()',
        '(dragover)': 'onDragOver($event)',
        '(dragleave)': 'onDragLeave($event)',
        '(drop)': 'onDrop($event)',
    },
})
export class FileDropComponent {
    readonly accept = input('');
    readonly multiple = input(false);
    readonly label = input.required<string>();
    readonly browseLabel = input.required<string>();
    readonly description = input('');
    readonly fileNames = input<readonly string[]>([]);
    readonly fileInputDataCy = input<string>();
    readonly browseButtonDataCy = input<string>();
    readonly filesSelected = output<FileList>();
    readonly filesDropped = output<FileList>();
    readonly dragActive = signal(false);

    private readonly acceptedTypes = computed(() =>
        this.accept()
            .toLowerCase()
            .split(',')
            .map(type => type.trim())
            .filter(Boolean),
    );

    onFileSelected(input: HTMLInputElement): void {
        if (input.files?.length) {
            const selection = new DataTransfer();
            Array.from(input.files).forEach(file => selection.items.add(file));
            input.value = '';
            this.filesSelected.emit(selection.files);
        }
    }

    onDragOver(event: DragEvent): void {
        const canDrop = this.canDrop(event.dataTransfer);
        this.dragActive.set(canDrop);
        if (canDrop) {
            event.preventDefault();
        }
    }

    onDragLeave(event: DragEvent): void {
        const target = event.currentTarget as HTMLElement;
        if (!target.contains(event.relatedTarget as Node | null)) {
            this.dragActive.set(false);
        }
    }

    onDrop(event: DragEvent): void {
        this.dragActive.set(false);
        const files = event.dataTransfer?.files;
        if (!files?.length) {
            return;
        }

        event.preventDefault();
        event.stopPropagation();
        if (!this.multiple() && files.length > 1) {
            return;
        }

        const acceptedTypes = this.acceptedTypes();
        if (
            acceptedTypes.length === 0 ||
            Array.from(files).every(file =>
                acceptedTypes.some(type =>
                    type.startsWith('.')
                        ? file.name.toLowerCase().endsWith(type)
                        : this.matchesMimeType(file.type, type),
                ),
            )
        ) {
            this.filesDropped.emit(files);
            this.filesSelected.emit(files);
        }
    }

    private canDrop(dataTransfer: DataTransfer | null): boolean {
        if (!dataTransfer?.types.includes('Files')) {
            return false;
        }

        const items = Array.from(dataTransfer.items).filter(
            item => item.kind === 'file',
        );
        if (!this.multiple() && items.length > 1) {
            return false;
        }

        const acceptedTypes = this.acceptedTypes();
        return items.every(
            item =>
                acceptedTypes.length === 0 ||
                !item.type ||
                // Filenames are protected during drag-over; check extensions on drop.
                acceptedTypes.some(
                    type =>
                        type.startsWith('.') ||
                        this.matchesMimeType(item.type, type),
                ),
        );
    }

    private matchesMimeType(mimeType: string, acceptedType: string): boolean {
        const type = mimeType.toLowerCase();
        return acceptedType.endsWith('/*')
            ? type.startsWith(acceptedType.slice(0, -1))
            : type === acceptedType;
    }
}
