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
    ElementRef,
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
    DataExplorerDataConfig,
    DataExplorerWidgetModel,
    DatasetMetadata,
    DatasetSummaryDto,
    DatalakeRestService,
    getSourceConfigDatasetIdentifier,
    SourceConfig,
    QueryConfig,
} from '@streampipes/platform-services';
import { Tuple2 } from '../../../../../core-model/base/Tuple2';
import { ActivatedRoute, Router } from '@angular/router';
import { ChartConfigurationService } from '../../../../../chart-shared/services/chart-configuration.service';
import { FieldSelectionPanelComponent } from './field-selection-panel/field-selection-panel.component';
import { GroupSelectionPanelComponent } from './group-selection-panel/group-selection-panel.component';
import { TableVisConfig } from '../../../../../chart-shared/components/charts/table/model/table-widget.model';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';
import { ResultLabelService } from '../../../../../chart-shared/services/result-label.service';
import { FieldProvider } from '../../../../../chart-shared/models/dataview-dashboard.model';
import { ChartTypeService } from '../../../../../chart-shared/services/chart-type.service';
import { MatButton } from '@angular/material/button';
import {
    FormFieldComponent,
    SpAlertBannerComponent,
} from '@streampipes/shared-ui';
import { merge, Subscription } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatFormField } from '@angular/material/form-field';
import {
    MatButtonToggle,
    MatButtonToggleGroup,
} from '@angular/material/button-toggle';
import { DatasetPickerComponent } from './dataset-picker.component';
import { FormsModule } from '@angular/forms';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatProgressSpinner } from '@angular/material/progress-spinner';
import { MatInput } from '@angular/material/input';
import { AggregateConfigurationComponent } from './aggregate-configuration/aggregate-configuration.component';
import { FillConfigurationComponent } from './fill-configuration/fill-configuration.component';
import {
    FilterSelectionPanelComponent,
    isCompleteFilter,
} from './filter-selection-panel/filter-selection-panel.component';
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
        DatasetPickerComponent,
        MatButtonToggleGroup,
        MatButtonToggle,
        SpAlertBannerComponent,
        MatButton,
        MatFormField,
        FormsModule,
        FormFieldComponent,
        MatCheckbox,
        MatInput,
        MatProgressSpinner,
        AggregateConfigurationComponent,
        FillConfigurationComponent,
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

    @Input() dataConfig: DataExplorerDataConfig;
    @Input() dataLakeMeasure: DatasetMetadata;
    @Input() newWidgetMode: boolean;
    @Input() widgetId: string;
    @Input() currentlyConfiguredWidget: DataExplorerWidgetModel;

    @Output() createWidgetEmitter: EventEmitter<
        Tuple2<DatasetMetadata, DataExplorerWidgetModel>
    > = new EventEmitter<Tuple2<DatasetMetadata, DataExplorerWidgetModel>>();
    @Output() dataLakeMeasureChange: EventEmitter<DatasetMetadata> =
        new EventEmitter<DatasetMetadata>();
    @Output() datasetChanged = new EventEmitter<void>();
    @Output() configureVisualizationEmitter: EventEmitter<void> =
        new EventEmitter<void>();

    @ViewChild('fieldSelectionPanel')
    fieldSelectionPanel: FieldSelectionPanelComponent;

    @ViewChild('groupSelectionPanel')
    groupSelectionPanel: GroupSelectionPanelComponent;

    private readonly defaultRawLimit = 100;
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
    private dataRefreshTimeout?: ReturnType<typeof setTimeout>;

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
        this.syncCurrentMeasure();
        this.loadPipelinesAndDatasets();
    }

    ngOnDestroy(): void {
        this.measurementRequest?.unsubscribe();
        clearTimeout(this.dataRefreshTimeout);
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

    private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

    focusFields(): void {
        this.openSection('field');
    }

    openSection(panel: 'field' | 'filter' | 'group', focus = true): void {
        const section =
            this.host.nativeElement.querySelector<HTMLDetailsElement>(
                `sp-${panel}-selection-panel details`,
            );
        if (section) {
            section.open = true;
            if (focus) section.querySelector('summary')?.focus();
        } else if (focus) {
            this.host.nativeElement
                .querySelector<HTMLButtonElement>('sp-dataset-picker button')
                ?.focus();
        }
    }

    clearMeasure(sourceConfig: SourceConfig): void {
        this.cancelMeasurement();
        this.dismissChanges();
        clearTimeout(this.dataRefreshTimeout);
        this.pendingDatasetRefresh.set(false);
        this.dataLakeMeasure = undefined;
        sourceConfig.datasetId = undefined;
        sourceConfig.measureName = '';
        sourceConfig.measure = undefined;
        sourceConfig.queryConfig.fields = [];
        sourceConfig.queryConfig.groupBy = [];
        sourceConfig.queryConfig.selectedFilters = [];
        delete sourceConfig.queryConfig.filterExpression;
        sourceConfig.queryConfig.resultLabelOverrides = {};
        this.selectedDataset = undefined;
        this.dataLakeMeasureChange.emit(undefined);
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
                this.applySelectedMeasurement(measure, !!dataset);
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
        isSelection: boolean,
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
        if (isSelection && switchingDataset) {
            const { query, changes } = reconcileDataset(
                previousMeasure,
                measure,
                sourceConfig.queryConfig,
                this.fieldProviderService,
                this.fieldSelectionPanel?.automaticFields ?? false,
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
        this.dataLakeMeasure = measure;
        sourceConfig.datasetId = measure.elementId;
        sourceConfig.measureName = measure.measureName;
        sourceConfig.measure = measure;
        this.selectedDataset = this.findDatasetSummary(measure.elementId);

        sourceConfig.queryConfig.fields ??= [];
        sourceConfig.queryConfig.groupBy ??= [];
        this.dataLakeMeasureChange.emit(measure);

        if (!isSelection) {
            return;
        }

        this.pendingDatasetRefresh.set(true);
        if (this.fieldSelectionPanel) {
            this.fieldSelectionPanel.applyDefaultFields(!previousMeasure);
            if (!this.fieldSelectionPanel.selectedNames.length) {
                this.openSection('field', false);
            }
        }

        if (this.groupSelectionPanel) {
            this.groupSelectionPanel.applyDefaultFields();
        }

        if (this.fieldSelectionPanel) {
            this.scheduleDataRefresh();
        }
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
        const change = this.changes;
        if (!change) return;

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
        if (!hasDatasetChanges(change)) this.dismissChanges();
    }

    undoDatasetSwitch(): void {
        const previous = this.undoState;
        if (!previous) return;
        this.dismissChanges();
        this.cancelMeasurement();
        this.sourceConfig.queryConfig = previous.query;
        this.currentlyConfiguredWidget.visualizationConfig =
            previous.visualization;
        this.applySelectedMeasurement(previous.measure, false);
        this.fieldSelectionPanel.fieldSearch = '';
        this.scheduleDataRefresh('restore');
    }

    private syncCurrentMeasure(): void {
        if (this.sourceConfig?.measure) {
            this.dataLakeMeasure = this.sourceConfig.measure;
            this.dataLakeMeasureChange.emit(this.sourceConfig.measure);
        }
        this.syncSelectedDatasetSummary();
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
        return (
            this.sourceConfig.measure?.eventSchema.eventProperties.some(
                property =>
                    this.fieldProviderService.isDimensionProperty(property),
            ) ?? false
        );
    }

    get hasGrouping(): boolean {
        return (
            this.sourceConfig.queryConfig.groupBy?.some(
                field => field.selected,
            ) ?? false
        );
    }

    @ViewChild('limitInput') limitInput?: ElementRef<HTMLInputElement>;

    editLimit(): void {
        const input = this.limitInput?.nativeElement;
        if (!input) return;
        input.closest('details').open = true;
        input.focus();
        input.select();
    }

    updatePaging(key: 'limit' | 'page', input: HTMLInputElement): void {
        const query = this.sourceConfig.queryConfig;
        const value = input.valueAsNumber;
        // An empty page or limit would disable paging on the next refresh.
        if (!Number.isSafeInteger(value) || value < 1) {
            input.value = String(query[key] ?? '');
            return;
        }
        if (value === query[key] && query.limit && query.page) return;
        query[key] = value;
        this.ensureRawPaging(query);
        this.triggerDataRefresh();
    }

    private ensureRawPaging(query: QueryConfig): void {
        query.page ||= 1;
        query.limit ||= this.defaultRawLimit;
    }

    changeDataAggregation() {
        if (this.sourceConfig.queryType === 'raw') {
            this.ensureRawPaging(this.sourceConfig.queryConfig);
        }
        this.fieldSelectionPanel.applyDefaultFields();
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
                limit: this.defaultRawLimit,
                page: 1,
                aggregationTimeUnit: 'd',
                aggregationValue: 1,
                fill: 'none',
            },
            queryType: 'raw',
        };
    }

    makeVisualizationConfig(fields: FieldProvider): TableVisConfig {
        return {
            configurationValid: true,
            highlightedColumns: [],
            highlightedColumnColors: {},
            pageSize: 20,
            stickyHeaders: true,
            searchValue: '',
            selectedColumns: fields.allFields,
        };
    }

    onInitialFieldSelection(): void {
        const defaultWidgetCreated = this.createDefaultWidget();
        if (defaultWidgetCreated || this.pendingDatasetRefresh()) {
            this.scheduleDataRefresh();
        }
    }

    createDefaultWidget(): boolean {
        if (this.checkIfDefaultTableShouldBeShown()) {
            const fields = this.fieldProviderService.generateFieldLists(
                this.dataConfig.sourceConfigs,
            );
            this.currentlyConfiguredWidget.visualizationConfig =
                this.makeVisualizationConfig(fields);
            this.currentlyConfiguredWidget.widgetType = 'table';
            this.widgetTypeService.notify({
                widgetId: this.currentlyConfiguredWidget.elementId,
                newWidgetTypeId: this.currentlyConfiguredWidget.widgetType,
                deferInitialDataLoad: true,
            });

            this.createWidgetEmitter.emit({
                a: this.dataLakeMeasure,
                b: this.currentlyConfiguredWidget,
            });

            return true;
        }

        return false;
    }

    /**
     * This method checks if there is at least one data source and that no widget type is already configured.
     */
    checkIfDefaultTableShouldBeShown(): boolean {
        return (
            !!this.sourceConfig && !this.currentlyConfiguredWidget.widgetType
        );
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
        clearTimeout(this.dataRefreshTimeout);
        this.dataRefreshTimeout = setTimeout(() => {
            this.widgetConfigService.notify({
                refreshData: true,
                refreshView: true,
                datasetChange,
            });
            this.pendingDatasetRefresh.set(false);
        });
    }

    navigateToConnect(): void {
        this.router.navigate(['connect']);
    }

    navigateToPipelines(): void {
        this.router.navigate(['pipelines']);
    }
}
