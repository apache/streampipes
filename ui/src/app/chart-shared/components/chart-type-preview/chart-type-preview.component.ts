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

import { Component, input } from '@angular/core';
import { MatIcon } from '@angular/material/icon';

@Component({
    selector: 'sp-chart-type-preview',
    imports: [MatIcon],
    host: { 'aria-hidden': 'true' },
    template: `
        <svg viewBox="0 0 40 28" fill="currentColor">
            @switch (chart().id) {
                @case ('time-series-chart') {
                    <path
                        d="M2 21 9 14 15 18 24 6 31 11 38 3V26H2Z"
                        opacity=".16"
                    />
                    <path d="M2 21 9 14 15 18 24 6 31 11 38 3" class="line" />
                }
                @case ('table') {
                    <rect
                        x="3"
                        y="3"
                        width="34"
                        height="22"
                        rx="2"
                        opacity=".16"
                    />
                    <path d="M3 3H37V9H3Z" />
                    <path d="M3 17H37 M14 9V25 M26 9V25" class="grid-lines" />
                }
                @case ('gauge') {
                    <path
                        d="M4 23A16 16 0 0 1 36 23"
                        class="arc"
                        opacity=".22"
                    />
                    <path d="M4 23A16 16 0 0 1 26 8.2" class="arc" />
                    <path d="M20 23 25 12" class="line" />
                    <circle cx="20" cy="23" r="2.5" />
                }
                @case ('histogram-chart') {
                    <path
                        d="M2 21H7V26H2Z M8 14H13V26H8Z M14 3H19V26H14Z M20 8H25V26H20Z M26 16H31V26H26Z M32 22H37V26H32Z"
                    />
                }
                @case ('pie-chart') {
                    <path d="M19 3A11.5 11.5 0 1 0 30.5 14.5H19Z" />
                    <path d="M21 1.5A11 11 0 0 1 32 12.5H21Z" class="accent" />
                }
                @case ('scatter-chart') {
                    <path
                        d="M4 22h.1 M9 15h.1 M12 20h.1 M15 10h.1 M21 14h.1 M24 7h.1 M30 12h.1 M35 4h.1"
                        class="dots"
                    />
                }
                @case ('density-chart') {
                    <g transform="rotate(-27 20 14)">
                        <ellipse cx="20" cy="14" rx="19" ry="10" opacity=".2" />
                        <ellipse cx="21" cy="14" rx="13" ry="7" opacity=".5" />
                        <ellipse cx="22" cy="14" rx="7" ry="4" />
                    </g>
                }
                @case ('heatmap') {
                    <path d="M2 3H38V25H2Z" opacity=".18" />
                    <path d="M2 3H15V25H2Z M26 3H32V25H26Z" opacity=".46" />
                    <path d="M8 3H14V25H8Z M32 3H38V25H32Z" />
                    <path d="M20 3H26V25H20Z" class="accent" />
                }
                @case ('status-heatmap') {
                    <path d="M2 4H26V9H2Z M17 12H38V17H17Z M2 20H32V25H2Z" />
                    <path
                        d="M28 4H38V9H28Z M2 12H15V17H2Z M34 20H38V25H34Z"
                        class="accent"
                    />
                }
                @case ('value-heatmap-chart') {
                    <path d="M2 3H38V25H2Z" opacity=".2" />
                    <path
                        d="M2 18H9V25H2Z M10 10H23V17H10Z M24 3H30V10H24Z M31 10H38V17H31Z"
                    />
                    <path
                        d="M10 18H16V25H10Z M24 10H30V17H24Z"
                        class="accent"
                    />
                }
                @case ('progress-bar') {
                    <rect
                        x="2"
                        y="10"
                        width="36"
                        height="8"
                        rx="2"
                        opacity=".2"
                    />
                    <rect x="2" y="10" width="24" height="8" rx="2" />
                }
                @case ('indicator-chart') {
                    <text
                        x="20"
                        y="21"
                        text-anchor="middle"
                        font-size="20"
                        font-weight="bold"
                    >
                        42
                    </text>
                }
                @case ('value-card') {
                    <path d="M3 4H18V24H3Z M22 4H37V24H22Z" opacity=".18" />
                    <path d="M6 9H15 M25 9H34" class="line" />
                    <path d="M6 14H13V19H6Z M25 14H32V19H25Z" />
                }
                @default {
                    <foreignObject x="0" y="0" width="40" height="28">
                        <mat-icon>{{
                            chart().icon || 'insert_chart'
                        }}</mat-icon>
                    </foreignObject>
                }
            }
        </svg>
    `,
    styles: `
        :host {
            display: block;
            width: 2.5rem;
            flex-shrink: 0;
            color: var(--color-chart-1);
        }
        svg {
            display: block;
            width: 100%;
        }
        .line,
        .grid-lines,
        .arc,
        .dots {
            fill: none;
            stroke: currentColor;
            stroke-width: 2.5;
            stroke-linejoin: round;
            stroke-linecap: round;
        }
        .grid-lines {
            stroke-width: 1;
        }
        .arc {
            stroke-width: 5;
            stroke-linecap: butt;
        }
        .dots {
            stroke-width: 4;
        }
        .accent {
            fill: var(--color-chart-2);
        }
        mat-icon {
            display: block;
            margin: auto;
            width: 28px;
            height: 28px;
            font-size: 28px;
        }
    `,
})
export class ChartTypePreviewComponent {
    readonly chart = input.required<{ id: string; icon?: string }>();
}
