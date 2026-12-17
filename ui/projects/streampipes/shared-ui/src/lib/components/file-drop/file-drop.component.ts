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

    onFileSelected(input: HTMLInputElement): void {
        if (input.files?.length) {
            this.filesSelected.emit(input.files);
        }
    }

    onDragOver(event: DragEvent): void {
        event.preventDefault();
        this.dragActive.set(true);
    }

    onDragLeave(event: DragEvent): void {
        const target = event.currentTarget as HTMLElement;
        if (!target.contains(event.relatedTarget as Node | null)) {
            this.dragActive.set(false);
        }
    }

    onDrop(event: DragEvent): void {
        event.preventDefault();
        event.stopPropagation();
        this.dragActive.set(false);
        const files = event.dataTransfer?.files;
        if (!files?.length) {
            return;
        }

        const acceptedTypes = this.accept()
            .toLowerCase()
            .split(',')
            .map(type => type.trim())
            .filter(Boolean);
        if (
            acceptedTypes.length === 0 ||
            Array.from(files).every(file =>
                acceptedTypes.some(type =>
                    type.startsWith('.')
                        ? file.name.toLowerCase().endsWith(type)
                        : type.endsWith('/*')
                          ? file.type
                                .toLowerCase()
                                .startsWith(type.slice(0, -1))
                          : file.type.toLowerCase() === type,
                ),
            )
        ) {
            this.filesDropped.emit(files);
            this.filesSelected.emit(files);
        }
    }
}
