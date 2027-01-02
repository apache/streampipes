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
    Input,
    OnInit,
    Signal,
    inject,
    signal,
} from '@angular/core';
import { CdkTrapFocus } from '@angular/cdk/a11y';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { ColorPickerDirective, ColorPickerService } from 'ngx-color-picker';
import { TranslatePipe } from '@ngx-translate/core';
import { LabelsService, SpLabel } from '@streampipes/platform-services';
import {
    DialogRef,
    FormFieldComponent,
    SpColorizationService,
    SpLabelComponent,
} from '@streampipes/shared-ui';

@Component({
    selector: 'sp-edit-label',
    templateUrl: './edit-label.component.html',
    styleUrls: ['./edit-label.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [
        CdkTrapFocus,
        ColorPickerDirective,
        FormFieldComponent,
        SpLabelComponent,
        MatFormField,
        MatInput,
        FormsModule,
        MatButton,
        TranslatePipe,
    ],
})
export class SpEditLabelComponent implements OnInit {
    private readonly service = inject(LabelsService);
    private readonly colors = inject(SpColorizationService);
    private readonly picker = inject(ColorPickerService);
    readonly dialog = inject(DialogRef<SpEditLabelComponent>);

    @Input() label?: SpLabel;
    @Input() labels: Signal<SpLabel[]> = signal([]);

    draft: SpLabel;
    hex: string;
    pickerOpen = false;
    readonly saving = signal(false);
    readonly failed = signal(false);

    ngOnInit(): void {
        this.draft = this.label
            ? { ...this.label }
            : {
                  label: '',
                  description: '',
                  color: this.colors.generateRandomColor(),
              };
        // Present existing RGBA colors in hex without rewriting them on unrelated edits.
        const color =
            this.picker.stringToHsva(this.draft.color, true) ??
            this.picker.stringToHsva(this.draft.color);
        this.hex = color
            ? this.picker.outputFormat(
                  color,
                  'hex',
                  color.a < 1 ? 'always' : 'disabled',
              )
            : this.draft.color;
    }

    get invalidHex(): boolean {
        return !/^#?[0-9a-f]{6}([0-9a-f]{2})?$/i.test(this.hex);
    }

    updateColor(hex: string): void {
        this.hex = hex.trim();
        if (!this.invalidHex) {
            this.draft.color = this.hex.startsWith('#')
                ? this.hex
                : '#' + this.hex;
        }
    }

    get duplicate(): boolean {
        const trimmed = this.draft.label.trim();
        // Existing duplicates may still be edited without renaming them.
        if (trimmed === this.label?.label.trim()) return false;
        const name = trimmed.toLowerCase();
        return this.labels().some(
            other =>
                other._id !== this.label?._id &&
                other.label.trim().toLowerCase() === name,
        );
    }

    saveLabel(): void {
        const label = this.draft.label.trim();
        if (this.saving() || !label || this.duplicate || this.invalidHex)
            return;

        this.failed.set(false);
        this.pickerOpen = false;
        this.saving.set(true);
        this.dialog.disableClose = true;
        const value = {
            ...this.draft,
            label,
            description: this.draft.description?.trim() ?? '',
        };
        const request = this.label
            ? this.service.updateLabel(value)
            : this.service.addLabel(value);
        request.subscribe({
            next: () => this.dialog.close(true),
            error: () => {
                this.dialog.disableClose = false;
                this.saving.set(false);
                this.failed.set(true);
            },
        });
    }
}
