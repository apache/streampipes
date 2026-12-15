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
    Component,
    Input,
    OnChanges,
    OnDestroy,
    output,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    DatalakeRestService,
    DatasetMetadata,
    FieldConfig,
    FilterExpressionGroup,
    getSourceConfigDatasetIdentifier,
    SelectedFilter,
    SourceConfig,
} from '@streampipes/platform-services';
import { Subscription } from 'rxjs';
import { ChartConfigurationService } from '../../../../../../chart-shared/services/chart-configuration.service';
import { ChartFieldProviderService } from '../../../../../../chart-shared/services/chart-field-provider.service';
import {
    DialogService,
    PanelType,
    SpAlertBannerComponent,
} from '@streampipes/shared-ui';
import { MatButton } from '@angular/material/button';
import { FilterSelectionPanelRowComponent } from './filter-selection-panel-row/filter-selection-panel-row.component';
import { TranslatePipe } from '@ngx-translate/core';
import {
    AdvancedFilterDialogComponent,
    AdvancedFilterDialogResult,
} from './advanced-filter-dialog/advanced-filter-dialog.component';
import { FilterExpressionPreviewService } from './filter-expression-preview.service';
import { ChartSettingsSectionComponent } from '../../../../../../chart-shared/components/chart-config/settings-section.component';

export function isCompleteFilter(filter: SelectedFilter): boolean {
    return (
        !!filter.field &&
        !!filter.operator &&
        filter.value != null &&
        filter.value !== ''
    );
}

@Component({
    selector: 'sp-filter-selection-panel',
    templateUrl: './filter-selection-panel.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartSettingsSectionComponent,
        MatButton,
        FilterSelectionPanelRowComponent,
        TranslatePipe,
        SpAlertBannerComponent,
    ],
})
export class FilterSelectionPanelComponent implements OnChanges, OnDestroy {
    private widgetConfigService = inject(ChartConfigurationService);
    private fieldProviderService = inject(ChartFieldProviderService);
    private dataLakeRestService = inject(DatalakeRestService);
    private dialogService = inject(DialogService);
    private filterExpressionPreviewService = inject(
        FilterExpressionPreviewService,
    );

    @Input() sourceConfig: SourceConfig;

    // The parent reuses sourceConfig when changing the dataset.
    @Input() measure: DatasetMetadata;
    readonly filtersEdited = output<void>();
    possibleFields: FieldConfig[] = [];
    tagValues = new Map<string, string[]>();
    private completeRows = new WeakSet<SelectedFilter>();
    private tagRequest?: Subscription;

    get activeFilterCount(): number {
        return this.sourceConfig.queryConfig.selectedFilters.filter(
            isCompleteFilter,
        ).length;
    }

    ngOnChanges(): void {
        this.tagRequest?.unsubscribe();
        this.tagValues = new Map();
        const filters = this.sourceConfig.queryConfig.selectedFilters;
        this.completeRows = new WeakSet(filters.filter(isCompleteFilter));
        filters.forEach(filter => {
            filter.chainingOperator ??= 'AND';
        });

        // Filters run before aggregation, so dimensions remain available in every mode.
        this.possibleFields = [];
        const dimensions: string[] = [];
        for (const property of this.measure.eventSchema.eventProperties) {
            this.possibleFields.push({
                runtimeName: property.runtimeName,
                numeric: this.fieldProviderService.isNumber(property),
                selected: false,
            });
            if (this.fieldProviderService.isDimensionProperty(property)) {
                dimensions.push(property.runtimeName);
            }
            this.tagValues.set(
                property.runtimeName,
                this.fieldProviderService.isBoolean(property)
                    ? ['true', 'false']
                    : [],
            );
        }
        this.tagRequest = this.dataLakeRestService
            .getTagValues(
                getSourceConfigDatasetIdentifier(this.sourceConfig),
                dimensions,
            )
            .subscribe(response => {
                for (const [key, values] of Object.entries(response)) {
                    this.tagValues.set(key, values);
                }
            });
    }

    ngOnDestroy(): void {
        this.tagRequest?.unsubscribe();
    }

    addFilter() {
        const newFilter: SelectedFilter = {
            operator: '=',
            value: '',
            chainingOperator: 'AND',
        };
        this.sourceConfig.queryConfig.selectedFilters.push(newFilter);
        this.filtersEdited.emit();
    }

    remove(index: number) {
        const [removed] = this.sourceConfig.queryConfig.selectedFilters.splice(
            index,
            1,
        );
        this.simpleFilterEdited(isCompleteFilter(removed));
    }

    onFilterChange(filter: SelectedFilter): void {
        // Clearing an applied row changes the query. Editing a draft does not.
        const wasComplete = this.completeRows.has(filter);
        const complete = isCompleteFilter(filter);
        if (complete) {
            this.completeRows.add(filter);
        } else {
            this.completeRows.delete(filter);
        }
        this.simpleFilterEdited(wasComplete || complete);
    }

    private simpleFilterEdited(affectsQuery: boolean): void {
        this.filtersEdited.emit();
        if (affectsQuery && !this.hasAdvancedFilterExpression()) {
            this.refreshQuery();
        }
    }

    openAdvancedFilterDialog(): void {
        const dialogRef = this.dialogService.open(
            AdvancedFilterDialogComponent,
            {
                panelType: PanelType.SLIDE_IN_PANEL,
                title: 'Advanced Filter',
                width: '60vw',
                data: {
                    existingExpression:
                        this.sourceConfig.queryConfig.filterExpression,
                    selectedFilters: this.cloneSelectedFilters(
                        this.sourceConfig.queryConfig.selectedFilters,
                    ),
                    possibleFields: this.possibleFields,
                    tagValues: this.tagValues,
                },
            },
        );

        dialogRef
            .afterClosed()
            .subscribe((result?: AdvancedFilterDialogResult) => {
                if (!result) {
                    return;
                }

                if (result.action === 'clear') {
                    delete this.sourceConfig.queryConfig.filterExpression;
                } else if (result.action === 'save' && result.expression) {
                    this.sourceConfig.queryConfig.filterExpression =
                        this.cloneExpression(result.expression);
                }

                this.filtersEdited.emit();
                this.refreshQuery();
            });
    }

    hasAdvancedFilterExpression(): boolean {
        return !!this.sourceConfig.queryConfig.filterExpression;
    }

    disableAdvancedFilter(): void {
        delete this.sourceConfig.queryConfig.filterExpression;
        this.filtersEdited.emit();
        this.refreshQuery();
    }

    advancedFilterSummary(): string {
        return this.filterExpressionPreviewService.format(
            this.sourceConfig.queryConfig.filterExpression,
        );
    }

    private refreshQuery(): void {
        this.widgetConfigService.notify({
            refreshData: true,
            refreshView: true,
        });
    }

    private cloneExpression(
        expression: FilterExpressionGroup,
    ): FilterExpressionGroup {
        return {
            type: 'group',
            operator: expression.operator ?? 'AND',
            children: expression.children.map(child =>
                child.type === 'group'
                    ? this.cloneExpression(child)
                    : {
                          type: 'condition',
                          field: child.field,
                          operator: child.operator,
                          condition: child.condition,
                      },
            ),
        };
    }

    private cloneSelectedFilters(filters: SelectedFilter[]): SelectedFilter[] {
        return filters.map(filter => ({
            ...filter,
            field: filter.field ? { ...(filter.field as any) } : undefined,
        }));
    }
}
