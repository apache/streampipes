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
    DestroyRef,
    afterNextRender,
    AfterRenderRef,
    Injector,
    signal,
    EventEmitter,
    Input,
    OnDestroy,
    OnInit,
    Output,
    ViewChild,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import {
    isCompleteFilter,
    DataExplorerDataConfig,
    DataExplorerWidgetModel,
    DataExplorerField,
    DatasetMetadata,
    DatasetSummaryDto,
    DatalakeRestService,
    getSourceConfigDatasetIdentifier,
    SourceConfig,
    QueryConfig,
} from '@streampipes/platform-services';
import { buildQueryFields } from './query-fields';
import { ActivatedRoute, Router } from '@angular/router';
import { ChartConfigurationService } from '../../../../../chart-shared/services/chart-configuration.service';
import { FieldSelectionPanelComponent } from './field-selection-panel/field-selection-panel.component';
import { GroupSelectionPanelComponent } from './group-selection-panel/group-selection-panel.component';
import { TableVisConfig } from '../../../../../chart-shared/components/charts/table/model/table-widget.model';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';
import { ResultLabelService } from '../../../../../chart-shared/services/result-label.service';
import { ChartTypeService } from '../../../../../chart-shared/services/chart-type.service';
import { MatButton } from '@angular/material/button';
import { SpAlertBannerComponent } from '@streampipes/shared-ui';
import { merge, Subscription } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
    DEFAULT_RAW_LIMIT,
    QueryConfigurationComponent,
} from './query-configuration.component';
import { DatasetChangesBannerComponent } from './dataset-changes-banner.component';
import { DatasetPickerComponent } from './dataset-picker.component';
import { FormsModule } from '@angular/forms';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatProgressSpinner } from '@angular/material/progress-spinner';
import { FilterSelectionPanelComponent } from './filter-selection-panel/filter-selection-panel.component';
import { OrderSelectionPanelComponent } from './order-selection-panel/order-selection-panel.component';
import { ResultLabelConfigurationComponent } from './result-label-configuration/result-label-configuration.component';
import { TranslatePipe } from '@ngx-translate/core';
import { ChartSettingsSectionComponent } from '../../../../../chart-shared/components/chart-config/settings-section.component';
import {
    DatasetChanges,
    hasDatasetChanges,
    reconcileDataset,
} from './dataset-reconciliation';

@Component({
    selector: 'sp-chart-data-settings',
    host: { class: 'flex-row' },
    templateUrl: './chart-data-settings.component.html',
    styleUrls: ['./chart-data-settings.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ChartSettingsSectionComponent,
        DatasetChangesBannerComponent,
        QueryConfigurationComponent,
        DatasetPickerComponent,
        SpAlertBannerComponent,
        MatButton,
        FormsModule,
        MatCheckbox,
        MatProgressSpinner,
        FieldSelectionPanelComponent,
        FilterSelectionPanelComponent,
        GroupSelectionPanelComponent,
        OrderSelectionPanelComponent,
        ResultLabelConfigurationComponent,
        TranslatePipe,
    ],
})
export class ChartDataSettingsComponent implements OnInit, OnDestroy {
    private datalakeRestService = inject(DatalakeRestService);
    private widgetConfigService = inject(ChartConfigurationService);
    private fieldProviderService = inject(ChartFieldProviderService);
    private resultLabels = inject(ResultLabelService);
    private widgetTypeService = inject(ChartTypeService);
    private router = inject(Router);
    private route = inject(ActivatedRoute);

    @Input({ required: true })
    currentlyConfiguredWidget: DataExplorerWidgetModel;
    @Output() defaultWidgetCreated = new EventEmitter<void>();
    @Output() datasetChanged = new EventEmitter<void>();

    get dataConfig(): DataExplorerDataConfig {
        return this.currentlyConfiguredWidget
            .dataConfig as DataExplorerDataConfig;
    }

    @ViewChild('fieldSelectionPanel')
    fieldSelectionPanel: FieldSelectionPanelComponent;

    @ViewChild('groupSelectionPanel')
    groupSelectionPanel: GroupSelectionPanelComponent;

    private readonly destroyRef = inject(DestroyRef);
    readonly datasetListState = signal<'loading' | 'ready' | 'error'>(
        'loading',
    );
    readonly availableDatasets = signal<DatasetSummaryDto[]>([]);
    selectedDataset: DatasetSummaryDto | undefined;

    changes?: DatasetChanges;
    undoState?: {
        measure: DatasetMetadata;
        query: QueryConfig;
        visualization: DataExplorerWidgetModel['visualizationConfig'];
    };
    readonly loadingDataset = signal(false);
    readonly failedDataset = signal<
        { name: string; dataset?: DatasetSummaryDto } | undefined
    >(undefined);
    private measurementRequest?: Subscription;
    private readonly pendingDatasetRefresh = signal(false);
    private readonly injector = inject(Injector);
    private refreshAfterRender?: AfterRenderRef;
    private automaticFields = false;
    resultFields: DataExplorerField[] = [];

    get sourceConfig(): SourceConfig | undefined {
        return this.dataConfig?.sourceConfigs?.[0];
    }

    get datasetChangePending(): boolean {
        return this.loadingDataset() || this.pendingDatasetRefresh();
    }

    constructor() {
        // Undo is only safe until the user edits the new chart.
        merge(
            this.widgetConfigService.configurationChangedSubject,
            this.widgetTypeService.chartTypeChangeSubject,
        )
            .pipe(takeUntilDestroyed())
            .subscribe(change => {
                if (!('datasetChange' in change)) {
                    this.undoState = undefined;
                }
            });
    }

    ngOnInit(): void {
        if (this.sourceConfig?.measure) {
            this.applySelectedMeasurement(this.sourceConfig.measure, 'initial');
        }
        this.loadPipelinesAndDatasets();
    }

    ngOnDestroy(): void {
        this.measurementRequest?.unsubscribe();
        this.refreshAfterRender?.destroy();
    }

    loadPipelinesAndDatasets(): void {
        this.datasetListState.set('loading');
        this.datalakeRestService
            .getMeasurementSummary()
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: response => {
                    this.initializeDatasets(response.resources);
                    this.datasetListState.set('ready');
                },
                error: () => this.datasetListState.set('error'),
            });
    }

    private initializeDatasets(datasets: DatasetSummaryDto[]): void {
        this.availableDatasets.set(
            datasets.sort((a, b) => a.measureName.localeCompare(b.measureName)),
        );
        if (!this.sourceConfig) {
            const dataset = this.findDefaultDataset();
            this.initializeSourceConfig(dataset);
            if (dataset) this.loadMeasurement(dataset);
        } else {
            this.syncSelectedDatasetSummary();
            if (
                !this.sourceConfig.measure &&
                getSourceConfigDatasetIdentifier(this.sourceConfig)
            ) {
                this.loadMeasurement();
            }
        }
    }

    findDefaultDataset(): DatasetSummaryDto | undefined {
        const queryParams = this.route.snapshot.queryParams;
        // datasetId is set by links to the chart editor; measureName is kept for older links
        const requestedDataset =
            queryParams.datasetId ?? queryParams.measureName;
        const matchingDataset = requestedDataset
            ? this.findDatasetSummary(requestedDataset)
            : undefined;

        return matchingDataset ?? this.availableDatasets()[0];
    }

    @ViewChild(FilterSelectionPanelComponent)
    private filters?: FilterSelectionPanelComponent;
    @ViewChild(DatasetPickerComponent) private picker?: DatasetPickerComponent;

    focusFields(): void {
        this.openSection('field');
    }

    openSection(panel: 'field' | 'filter' | 'group'): void {
        const target = {
            field: this.fieldSelectionPanel,
            group: this.groupSelectionPanel,
            filter: this.filters,
        }[panel];
        if (target) target.section().open(true);
        else this.picker?.focus();
    }

    clearMeasure(sourceConfig: SourceConfig): void {
        this.cancelMeasurement();
        this.dismissChanges();
        this.refreshAfterRender?.destroy();
        this.pendingDatasetRefresh.set(false);
        this.automaticFields = false;
        this.resultFields = [];
        sourceConfig.datasetId = undefined;
        sourceConfig.measureName = '';
        sourceConfig.measure = undefined;
        sourceConfig.queryConfig.fields = [];
        sourceConfig.queryConfig.groupBy = [];
        sourceConfig.queryConfig.selectedFilters = [];
        delete sourceConfig.queryConfig.filterExpression;
        sourceConfig.queryConfig.resultLabelOverrides = {};
        this.selectedDataset = undefined;
        this.datasetChanged.emit();
    }

    private cancelMeasurement(): void {
        this.measurementRequest?.unsubscribe();
        this.loadingDataset.set(false);
        this.failedDataset.set(undefined);
    }

    loadMeasurement(dataset?: DatasetSummaryDto): void {
        this.cancelMeasurement();
        const source = this.sourceConfig;
        if (!source) return;
        if (dataset) {
            this.selectedDataset = dataset;
            if (source.measure?.elementId === dataset.elementId) {
                source.datasetId = dataset.elementId;
                source.measureName = dataset.measureName;
                return;
            }
        }

        // Saved charts can still reference a dataset by name. The byName endpoint resolves both.
        const request = dataset
            ? this.datalakeRestService.getMeasurement(dataset.elementId)
            : this.datalakeRestService.getMeasurementByName(
                  getSourceConfigDatasetIdentifier(source),
              );
        this.loadingDataset.set(true);
        this.measurementRequest = request.subscribe({
            next: measure => {
                this.loadingDataset.set(false);
                // Keep the active query and dataset ID together until the request succeeds.
                this.applySelectedMeasurement(
                    measure,
                    dataset ? 'select' : 'initial',
                );
            },
            error: () => {
                this.syncSelectedDatasetSummary();
                this.loadingDataset.set(false);
                this.failedDataset.set({
                    name: dataset?.measureName ?? source.measureName,
                    dataset,
                });
            },
        });
    }

    private applySelectedMeasurement(
        measure: DatasetMetadata,
        action: 'select' | 'initial' | 'restore',
    ): void {
        const sourceConfig = this.sourceConfig;
        if (!sourceConfig) {
            return;
        }

        const previousMeasure = sourceConfig.measure;
        const switchingDataset = sourceConfig.datasetId
            ? sourceConfig.datasetId !== measure.elementId
            : !!sourceConfig.measureName &&
              sourceConfig.measureName !== measure.measureName;
        if (action === 'select' && switchingDataset) {
            const { query, changes } = reconcileDataset(
                previousMeasure,
                measure,
                sourceConfig.queryConfig,
                this.fieldProviderService,
                this.automaticFields,
            );
            this.changes = changes;
            this.undoState =
                previousMeasure && changes?.removedFilters.length
                    ? {
                          measure: previousMeasure,
                          query: sourceConfig.queryConfig,
                          visualization: structuredClone(
                              this.currentlyConfiguredWidget
                                  .visualizationConfig,
                          ),
                      }
                    : undefined;
            this.retainCompatibleLabels(query);
            sourceConfig.queryConfig = query;
        }
        // An embedded schema can be older than the saved source identifier.
        if (action !== 'initial' || !previousMeasure) {
            sourceConfig.datasetId = measure.elementId;
            sourceConfig.measureName = measure.measureName;
            sourceConfig.measure = measure;
        }
        this.selectedDataset = this.findDatasetSummary(measure.elementId);

        if (action === 'restore') {
            this.updateResultFields();
        } else {
            if (action === 'initial' || !previousMeasure) {
                this.automaticFields =
                    !sourceConfig.queryConfig.fields?.length &&
                    !this.changes?.removedFields.length;
            }
            this.prepareFields();
        }
        const created = this.createDefaultWidget();
        if (created || action !== 'initial') {
            this.scheduleDataRefresh(
                action === 'restore' ? 'restore' : 'switch',
            );
        }
    }

    private prepareFields(): void {
        const source = this.sourceConfig;
        Object.assign(
            source.queryConfig,
            buildQueryFields(
                source,
                this.fieldProviderService,
                this.automaticFields,
            ),
        );
        this.updateResultFields();
    }

    private updateResultFields(): void {
        this.resultFields = this.fieldProviderService
            .generateFieldLists([this.sourceConfig])
            .allFields.sort((a, b) => a.fullDbName.localeCompare(b.fullDbName));
    }

    private retainCompatibleLabels(query: QueryConfig): void {
        if (!query.resultLabelOverrides) return;
        // Keep labels for compatible fields across raw and aggregated query modes.
        const keys = new Set<string>();
        for (const field of query.fields) {
            for (const aggregation of [
                undefined,
                ...(field.aggregations ?? []),
            ]) {
                keys.add(
                    this.resultLabels.makeFieldKey({
                        fullDbName: this.fieldProviderService.makeFullDbName(
                            field,
                            aggregation,
                        ),
                        sourceIndex: 0,
                    }),
                );
            }
        }
        for (const key of Object.keys(query.resultLabelOverrides)) {
            if (!keys.has(key)) delete query.resultLabelOverrides[key];
        }
    }

    get activeSimpleFilters(): boolean {
        return this.sourceConfig.queryConfig.selectedFilters.some(
            isCompleteFilter,
        );
    }

    dismissChanges(): void {
        this.changes = undefined;
        this.undoState = undefined;
    }

    onSectionEdited(panel: 'field' | 'filter' | 'group'): void {
        if (panel === 'field') {
            this.automaticFields = false;
            this.updateResultFields();
        }
        if (!this.changes) return;
        const change = { ...this.changes };

        this.undoState = undefined;
        if (panel === 'field') {
            change.removedFields = [];
            change.changedFields = [];
        } else if (panel === 'group') {
            change.removedGroups = [];
        } else {
            change.removedFilters = [];
            change.advancedRemoved = false;
        }
        this.changes = hasDatasetChanges(change) ? change : undefined;
    }

    undoDatasetSwitch(): void {
        const previous = this.undoState;
        if (!previous) return;
        this.dismissChanges();
        this.cancelMeasurement();
        this.sourceConfig.queryConfig = previous.query;
        this.currentlyConfiguredWidget.visualizationConfig =
            previous.visualization;
        this.applySelectedMeasurement(previous.measure, 'restore');
    }

    private syncSelectedDatasetSummary(): void {
        this.selectedDataset = this.sourceConfig
            ? this.findDatasetSummary(
                  getSourceConfigDatasetIdentifier(this.sourceConfig),
              )
            : undefined;
    }

    /** Dataset names cannot equal a dataset ID, so matching both is unambiguous. */
    private findDatasetSummary(
        datasetIdOrName: string,
    ): DatasetSummaryDto | undefined {
        return (
            this.availableDatasets().find(
                dataset => dataset.elementId === datasetIdOrName,
            ) ??
            this.availableDatasets().find(
                dataset => dataset.measureName === datasetIdOrName,
            )
        );
    }

    get hasGroupableFields(): boolean {
        return !!this.sourceConfig.queryConfig.groupBy?.length;
    }

    get hasGrouping(): boolean {
        return (
            this.sourceConfig.queryConfig.groupBy?.some(
                field => field.selected,
            ) ?? false
        );
    }

    @ViewChild(QueryConfigurationComponent)
    queryConfiguration?: QueryConfigurationComponent;

    changeDataAggregation() {
        this.prepareFields();
        this.triggerDataRefresh();
    }

    initializeSourceConfig(dataset?: DatasetSummaryDto) {
        this.dataConfig.sourceConfigs = [this.makeSourceConfig(dataset)];
    }

    makeSourceConfig(dataset?: DatasetSummaryDto): SourceConfig {
        return {
            datasetId: dataset?.elementId,
            measureName: dataset?.measureName ?? '',
            queryConfig: {
                fields: [],
                groupBy: [],
                selectedFilters: [],
                resultLabelOverrides: {},
                limit: DEFAULT_RAW_LIMIT,
                page: 1,
                aggregationTimeUnit: 'd',
                aggregationValue: 1,
                fill: 'none',
            },
            queryType: 'raw',
        };
    }

    private makeVisualizationConfig(): TableVisConfig {
        return {
            configurationValid: true,
            highlightedColumns: [],
            highlightedColumnColors: {},
            pageSize: 20,
            stickyHeaders: true,
            searchValue: '',
            selectedColumns: [...this.resultFields],
        };
    }

    private createDefaultWidget(): boolean {
        const widget = this.currentlyConfiguredWidget;
        if (widget.widgetType) return false;

        widget.visualizationConfig = this.makeVisualizationConfig();
        widget.widgetType = 'table';
        this.widgetTypeService.notify({
            widgetId: widget.elementId,
            newWidgetTypeId: widget.widgetType,
            deferInitialDataLoad: true,
        });
        this.defaultWidgetCreated.emit();
        return true;
    }

    triggerDataRefresh() {
        this.widgetConfigService.notify({
            refreshData: true,
            refreshView: true,
        });
    }

    private scheduleDataRefresh(
        datasetChange: 'switch' | 'restore' = 'switch',
    ): void {
        // Keep saving disabled until the visualization has remapped its fields.
        this.pendingDatasetRefresh.set(true);
        this.datasetChanged.emit();
        this.refreshAfterRender?.destroy();
        this.refreshAfterRender = afterNextRender(
            () => {
                if (
                    !this.sourceConfig.queryConfig.fields.some(
                        field => field.selected,
                    )
                ) {
                    this.fieldSelectionPanel?.section().open();
                }
                this.widgetConfigService.notify({
                    refreshData: true,
                    refreshView: true,
                    datasetChange,
                });
                this.pendingDatasetRefresh.set(false);
            },
            { injector: this.injector },
        );
    }

    navigateToConnect(): void {
        this.router.navigate(['connect']);
    }

    navigateToPipelines(): void {
        this.router.navigate(['pipelines']);
    }
}
