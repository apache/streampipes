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
    afterNextRender,
    ChangeDetectionStrategy,
    Component,
    computed,
    ElementRef,
    inject,
    Injector,
    OnDestroy,
    output,
    signal,
    viewChild,
} from '@angular/core';
import { CdkTrapFocus } from '@angular/cdk/a11y';
import { formatDate } from '@angular/common';
import { MatButton } from '@angular/material/button';
import { MatOption, provideNativeDateAdapter } from '@angular/material/core';
import {
    MatDatepicker,
    MatDatepickerInput,
    MatDatepickerToggle,
} from '@angular/material/datepicker';
import { MatFormField, MatSuffix } from '@angular/material/form-field';
import { MatTooltip } from '@angular/material/tooltip';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatSelect } from '@angular/material/select';
import { _, TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    SpTableColumnFilter,
    SpTableColumnFilterOperator,
    SpTableColumnFilterOption,
} from '../sp-table.model';
import { FACETS, Facet } from '../../asset-browser/asset-context-index';
import { SpAssetBrowserService } from '../../asset-browser/asset-browser.service';
import { SpTableColumnFilterService } from './sp-table-column-filter.service';
import {
    columnFilterOperators,
    createColumnFilter,
    normalizeNumber,
    startOfDay,
} from './sp-table-column-filter.util';

const TEXT_COMMIT_DELAY_MS = 150;
const DATE_INPUT_OPERATORS: SpTableColumnFilterOperator[] = [
    'before',
    'onOrAfter',
    'between',
];

/**
 * Edits the filter of one column. Changes apply instantly, typed text with
 * the same delay as the name search of the table.
 */
@Component({
    selector: 'sp-table-column-filter-panel',
    templateUrl: './sp-table-column-filter-panel.component.html',
    styleUrls: ['./sp-table-column-filter-panel.component.scss'],
    changeDetection: ChangeDetectionStrategy.OnPush,
    // The datepicker needs a date adapter, also outside the app.
    providers: [provideNativeDateAdapter()],
    imports: [
        CdkTrapFocus,
        MatButton,
        MatFormField,
        MatIcon,
        MatTooltip,
        MatInput,
        MatOption,
        MatSelect,
        TranslatePipe,
        MatDatepicker,
        MatDatepickerInput,
        MatDatepickerToggle,
        MatSuffix,
    ],
})
export class SpTableColumnFilterPanelComponent implements OnDestroy {
    readonly closePanel = output<void>();
    readonly browser = inject(SpAssetBrowserService);
    readonly valueSearchPlaceholder = _('Search values');

    readonly filterService = inject(SpTableColumnFilterService);
    private readonly translate = inject(TranslateService);
    private readonly injector = inject(Injector);
    private readonly body = viewChild<ElementRef<HTMLElement>>('panelBody');

    readonly columnId = signal<string | undefined>(
        this.filterService.openFilter()?.columnId,
    );
    readonly draft = signal<SpTableColumnFilter | undefined>(undefined);

    readonly config = computed(() => {
        const columnId = this.columnId();
        return columnId ? this.filterService.config(columnId) : undefined;
    });
    readonly operators = computed(() =>
        this.config() ? columnFilterOperators(this.config()) : [],
    );
    readonly showValueList = computed(() => this.config()?.type === 'enum');
    readonly showTextInput = computed(
        () =>
            this.config()?.type === 'text' &&
            this.draft()?.operator !== 'empty',
    );
    readonly showDateInputs = computed(
        () =>
            this.config()?.type === 'date' &&
            DATE_INPUT_OPERATORS.includes(this.draft()?.operator),
    );
    readonly resultCount = computed(() => {
        this.filterService.filters();
        this.filterService.dataVersion();
        return this.filterService.resultCount();
    });
    readonly options = computed(() => {
        this.filterService.dataVersion();
        const columnId = this.columnId();
        return columnId ? this.filterService.options(columnId) : [];
    });
    readonly counts = computed(() => {
        this.filterService.dataVersion();
        const columnId = this.columnId();
        return columnId
            ? this.filterService.countValues(columnId)
            : new Map<string, number>();
    });
    // Kept as computed values, so the datepicker does not reset typed text.
    readonly dateFrom = computed(() => this.toDate(this.draft()?.value));
    readonly dateTo = computed(() => this.toDate(this.draft()?.valueTo));
    readonly facet = signal<Facet | undefined>(
        this.filterService.openFilter()?.facet,
    );
    readonly query = signal('');
    readonly isAsset = computed(() => this.config()?.type === 'assetContext');
    readonly facetTitle = computed(
        () => FACETS.find(f => f.key === this.facet())?.label,
    );
    readonly filteredOptions = computed(() =>
        this.options().filter(o => this.includes(this.optionText(o))),
    );
    readonly groups = computed(() => {
        const catalog = this.filterService.index();
        const selection = this.filterService.selection();
        return FACETS.filter(f => !this.facet() || this.facet() === f.key)
            .map(f => {
                const options = catalog?.available(f.key, selection) ?? [];
                const chip = this.filterService
                    .chips()
                    .find(c => c.key === f.key);
                return {
                    ...f,
                    summary: chip?.extra
                        ? chip.text + ' +' + chip.extra
                        : chip?.text,
                    options: options.filter(o => this.includes(o.label)),
                };
            })
            .filter(f => !this.query().trim() || f.options.length);
    });
    readonly showCategories = computed(
        () => !this.facet() && !this.query().trim(),
    );
    readonly showUnassigned = computed(
        () =>
            !this.facet() &&
            !!this.filterService.linkType &&
            this.includes(
                this.translate.instant(_('Without asset assignment')),
            ),
    );

    private includes(text: string): boolean {
        return text
            .toLocaleLowerCase()
            .includes(this.query().trim().toLocaleLowerCase());
    }

    drill(key?: Facet): void {
        this.facet.set(key);
        this.query.set('');
        afterNextRender(() => this.focusFirstControl(), {
            injector: this.injector,
        });
    }

    toggleAsset(key: Facet, id: string): void {
        const selection = this.filterService.selection();
        const ids = selection[key] ?? [];
        this.filterService.setContext({
            ...selection,
            unassigned: false,
            [key]: this.toggle(ids, id),
        });
    }

    toggleEnum(value: string): void {
        this.updateDraft({ values: this.toggle(this.draft().values, value) });
        this.commit();
    }

    private toggle(ids: string[], id: string): string[] {
        return ids.includes(id) ? ids.filter(v => v !== id) : [...ids, id];
    }

    readonly pickableConfigs = computed(() => this.filterService.configs());

    private commitTimer?: ReturnType<typeof setTimeout>;

    constructor() {
        this.resetDraft();
        afterNextRender(() => this.focusFirstControl(), {
            injector: this.injector,
        });
    }

    ngOnDestroy(): void {
        this.flushPendingCommit();
    }

    isColumnActive(columnId: string): boolean {
        return this.filterService.isActive(columnId);
    }

    /** Switches from the column list to the editor of the picked column. */
    selectColumn(columnId: string): void {
        this.filterService.open(
            columnId,
            this.filterService.openFilter().origin,
        );
        this.columnId.set(columnId);
        this.resetDraft();
        afterNextRender(() => this.focusFirstControl(), {
            injector: this.injector,
        });
    }

    setOperator(operator: SpTableColumnFilterOperator): void {
        this.updateDraft({ operator });
        this.commit();
    }

    setText(field: 'value' | 'valueTo', value: string): void {
        this.updateDraft({ [field]: value });
        this.scheduleCommit();
    }

    setDate(field: 'value' | 'valueTo', date: Date | null): void {
        const valid = date && !Number.isNaN(date.getTime());
        this.updateDraft({
            [field]: valid ? formatDate(date, 'yyyy-MM-dd', 'en-US') : '',
        });
        this.commit();
    }

    isSelected(value: string): boolean {
        return this.draft()?.values.includes(value) ?? false;
    }

    optionText(option: SpTableColumnFilterOption): string {
        return this.translate.instant(option.label);
    }

    count(value: string): number {
        return this.counts().get(value) ?? 0;
    }

    /** Applies a typed value right away and closes the panel. */
    submit(event: Event): void {
        event.preventDefault();
        this.done();
    }

    clear(): void {
        if (this.isAsset()) {
            if (this.facet()) this.filterService.removeFacet(this.facet());
            else this.filterService.setContext({});
            this.query.set('');
            this.focusFirstControl();
            return;
        }
        clearTimeout(this.commitTimer);
        this.commitTimer = undefined;
        if (this.columnId()) {
            this.filterService.clearFilter(this.columnId());
        }
        this.closePanel.emit();
    }

    /** Applies what the panel shows, so a preselected condition is not lost. */
    done(): void {
        this.commit();
        this.closePanel.emit();
    }

    private toDate(isoDate: string | undefined): Date | null {
        return isoDate ? new Date(startOfDay(isoDate)) : null;
    }

    private resetDraft(): void {
        const config = this.config();
        if (!config) {
            this.draft.set(undefined);
            return;
        }
        const stored = this.filterService.filter(config.columnId);
        this.draft.set(
            stored
                ? { ...stored, values: [...stored.values] }
                : createColumnFilter(config.type),
        );
    }

    private updateDraft(change: Partial<SpTableColumnFilter>): void {
        this.draft.update(draft => ({ ...draft, ...change }));
    }

    private scheduleCommit(): void {
        clearTimeout(this.commitTimer);
        this.commitTimer = setTimeout(
            () => this.commit(),
            TEXT_COMMIT_DELAY_MS,
        );
    }

    private flushPendingCommit(): void {
        if (this.commitTimer !== undefined) {
            this.commit();
        }
    }

    private commit(): void {
        clearTimeout(this.commitTimer);
        this.commitTimer = undefined;
        if (this.isAsset() || !this.columnId() || !this.draft()) {
            return;
        }
        // The draft keeps the typed text, so typing is not rewritten.
        const draft = this.draft();
        this.filterService.setFilter(
            this.columnId(),
            this.config()?.type === 'number'
                ? {
                      ...draft,
                      value: normalizeNumber(draft.value),
                      valueTo: normalizeNumber(draft.valueTo),
                  }
                : draft,
        );
    }

    private focusFirstControl(): void {
        const body = this.body()?.nativeElement;
        const first =
            body?.querySelector<HTMLElement>('input:not([type=checkbox])') ??
            body?.querySelector<HTMLElement>('mat-select,button');
        first?.focus();
    }
}
