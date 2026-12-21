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

import { CdkTrapFocus } from '@angular/cdk/a11y';
import { CdkConnectedOverlay, CdkOverlayOrigin } from '@angular/cdk/overlay';
import { Component, input, output, signal } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ColorPickerDirective } from 'ngx-color-picker';

@Component({
    selector: 'sp-chart-color-picker',
    imports: [
        CdkOverlayOrigin,
        CdkConnectedOverlay,
        CdkTrapFocus,
        ColorPickerDirective,
        TranslatePipe,
    ],
    template: `
        <button
            type="button"
            class="flex-row items-center gap-sm"
            [class.with-value]="showValue()"
            [disabled]="disabled()"
            [attr.aria-label]="label()"
            aria-haspopup="dialog"
            [attr.aria-expanded]="!!pickerColor()"
            cdkOverlayOrigin
            #origin="cdkOverlayOrigin"
            (click)="open(swatch)"
        >
            <span
                #swatch
                class="swatch"
                [style.background-color]="color()"
            ></span>
            @if (showValue()) {
                <span class="value">{{ color() }}</span>
            }
        </button>
        <ng-template
            cdkConnectedOverlay
            #overlay="cdkConnectedOverlay"
            [cdkConnectedOverlayOrigin]="origin"
            [cdkConnectedOverlayOpen]="!!pickerColor()"
            cdkConnectedOverlayHasBackdrop
            cdkConnectedOverlayBackdropClass="cdk-overlay-transparent-backdrop"
            cdkConnectedOverlayPush
            [cdkConnectedOverlayViewportMargin]="8"
            (backdropClick)="pickerColor.set(null)"
            (detach)="pickerColor.set(null)"
        >
            <div
                class="palette"
                role="dialog"
                aria-modal="true"
                [attr.aria-label]="label()"
                cdkTrapFocus
                [cdkTrapFocusAutoCapture]="true"
            >
                <span
                    [colorPicker]="pickerColor()"
                    cpDialogDisplay="inline"
                    [cpToggle]="true"
                    [cpPresetLabel]="'Preset colors' | translate"
                    [cpPresetColors]="presets()"
                    (colorPickerOpen)="overlay.overlayRef.updatePosition()"
                    (colorPickerChange)="colorChange.emit($event)"
                ></span>
            </div>
        </ng-template>
    `,
    styles: `
        :host {
            display: block;
            min-width: 0;
            flex-shrink: 0;
        }
        button {
            cursor: pointer;
            padding: 0;
            border: 0;
            background: transparent;
            border-radius: var(--radius-xs);
        }
        button:disabled {
            cursor: default;
            opacity: 0.45;
        }
        .swatch {
            flex-shrink: 0;
            box-sizing: border-box;
            width: 30px;
            height: 30px;
            border-radius: var(--radius-xs);
            border: 1px solid var(--color-border-subtle);
        }
        .with-value {
            width: 100%;
            min-height: 30px;
            padding-inline: var(--space-sm);
            border: 1px solid var(--color-border-subtle);
            background: var(--color-bg-0);
            color: var(--color-default-text);
        }
        .with-value .swatch {
            width: 0.85rem;
            height: 0.85rem;
        }
        .value {
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
        }
        .palette {
            max-height: calc(100dvh - var(--space-lg) * 2);
            overflow: auto;
            border-radius: var(--radius-sm);
            box-shadow: var(--shadow-overlay);
        }
    `,
})
export class ChartColorPickerComponent {
    readonly label = input.required<string>();
    readonly color = input.required<string>();
    readonly disabled = input(false);
    readonly showValue = input(false);
    readonly presets = input<string[]>([]);
    readonly colorChange = output<string>();
    protected readonly pickerColor = signal<string | null>(null);

    protected open(swatch: HTMLElement): void {
        // Resolve theme tokens in the active theme without overwriting the saved token.
        this.pickerColor.set(
            this.color()?.startsWith('var(')
                ? getComputedStyle(swatch).backgroundColor
                : this.color(),
        );
    }
}
