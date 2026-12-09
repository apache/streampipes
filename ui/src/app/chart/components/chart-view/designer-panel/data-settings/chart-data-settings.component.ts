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
} from '@streampipes/platform-services';
import { Tuple2 } from '../../../../../core-model/base/Tuple2';
import { ActivatedRoute, Router } from '@angular/router';
import { ChartConfigurationService } from '../../../../../chart-shared/services/chart-configuration.service';
import { FieldSelectionPanelComponent } from './field-selection-panel/field-selection-panel.component';
import { GroupSelectionPanelComponent } from './group-selection-panel/group-selection-panel.component';
import { TableVisConfig } from '../../../../../chart-shared/components/charts/table/model/table-widget.model';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';
import { FieldProvider } from '../../../../../chart-shared/models/dataview-dashboard.model';
import { ChartTypeService } from '../../../../../chart-shared/services/chart-type.service';
import {
    MatAccordion,
    MatExpansionPanel,
    MatExpansionPanelHeader,
} from '@angular/material/expansion';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatTooltip } from '@angular/material/tooltip';
import {
    FormFieldComponent,
    SpAlertBannerComponent,
    SearchSelectComponent,
    SplitSectionComponent,
} from '@streampipes/shared-ui';
import { MatFormField } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { FormsModule } from '@angular/forms';
import { NgClass } from '@angular/common';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatInput } from '@angular/material/input';
import { AggregateConfigurationComponent } from './aggregate-configuration/aggregate-configuration.component';
import { FillConfigurationComponent } from './fill-configuration/fill-configuration.component';
import { FilterSelectionPanelComponent } from './filter-selection-panel/filter-selection-panel.component';
import { OrderSelectionPanelComponent } from './order-selection-panel/order-selection-panel.component';
import { ResultLabelConfigurationComponent } from './result-label-configuration/result-label-configuration.component';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable } from 'rxjs';

@Component({
    selector: 'sp-chart-data-settings',
    host: { class: 'flex-row' },
    templateUrl: './chart-data-settings.component.html',
    styleUrls: ['./chart-data-settings.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        MatAccordion,
        MatExpansionPanel,
        MatExpansionPanelHeader,
        MatIconButton,
        MatTooltip,
        SplitSectionComponent,
        SpAlertBannerComponent,
        MatButton,
        MatFormField,
        MatIcon,
        MatRadioGroup,
        FormsModule,
        NgClass,
        MatRadioButton,
        FormFieldComponent,
        MatCheckbox,
        MatInput,
        SearchSelectComponent,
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
    @Output() configureVisualizationEmitter: EventEmitter<void> =
        new EventEmitter<void>();

    @ViewChild('fieldSelectionPanel')
    fieldSelectionPanel: FieldSelectionPanelComponent;

    @ViewChild('groupSelectionPanel')
    groupSelectionPanel: GroupSelectionPanelComponent;

    availableDatasets: DatasetSummaryDto[] = [];
    selectedDataset: DatasetSummaryDto | undefined;

    private pendingDatasetRefresh = false;
    private dataRefreshTimeout?: ReturnType<typeof setTimeout>;

    step = 0;

    expandFieldsDataSource = true;
    expandFieldsQuery = true;

    get sourceConfig(): SourceConfig | undefined {
        return this.dataConfig?.sourceConfigs?.[0];
    }

    ngOnInit(): void {
        this.syncCurrentMeasure();
        this.loadPipelinesAndDatasets();
    }

    ngOnDestroy(): void {
        clearTimeout(this.dataRefreshTimeout);
    }

    loadPipelinesAndDatasets() {
        this.datalakeRestService.getMeasurementSummary().subscribe(response => {
            this.availableDatasets = response.resources.sort((a, b) =>
                a.measureName.localeCompare(b.measureName),
            );
            this.syncSelectedDatasetSummary();

            if (!this.sourceConfig) {
                const defaultDataset = this.findDefaultDataset();
                this.initializeSourceConfig(defaultDataset);
                if (defaultDataset !== undefined) {
                    this.selectedDataset = defaultDataset;
                    this.loadMeasurement(
                        this.datalakeRestService.getMeasurement(
                            defaultDataset.elementId,
                        ),
                        true,
                        true,
                    );
                }
            } else if (
                !this.sourceConfig.measure &&
                this.sourceConfig.measureName
            ) {
                // the identifier is the element ID, or the name for charts stored
                // before they referenced datasets by ID; byName resolves both
                this.loadMeasurement(
                    this.datalakeRestService.getMeasurementByName(
                        getSourceConfigDatasetIdentifier(this.sourceConfig),
                    ),
                    false,
                    false,
                );
            }
        });
    }

    findDefaultDataset(): DatasetSummaryDto | undefined {
        const queryParams = this.route.snapshot.queryParams;
        // datasetId is set by links to the chart editor; measureName is kept for older links
        const requestedDataset =
            queryParams.datasetId ?? queryParams.measureName;
        const matchingDataset = requestedDataset
            ? this.findDatasetSummary(requestedDataset)
            : undefined;

        return matchingDataset ?? this.availableDatasets[0];
    }

    updateMeasure(sourceConfig: SourceConfig, dataset: DatasetSummaryDto) {
        sourceConfig.datasetId = dataset.elementId;
        sourceConfig.measureName = dataset.measureName;
        this.selectedDataset = dataset;
        this.loadMeasurement(
            this.datalakeRestService.getMeasurement(dataset.elementId),
            true,
            true,
        );
    }

    onDatasetSelectionChange(
        sourceConfig: SourceConfig,
        selectedDataset: DatasetSummaryDto | DatasetSummaryDto[] | undefined,
    ): void {
        if (Array.isArray(selectedDataset)) {
            return;
        }

        if (!selectedDataset) {
            this.clearMeasure(sourceConfig);
            return;
        }

        this.updateMeasure(sourceConfig, selectedDataset);
    }

    private clearMeasure(sourceConfig: SourceConfig): void {
        sourceConfig.datasetId = undefined;
        sourceConfig.measureName = '';
        sourceConfig.measure = undefined;
        sourceConfig.queryConfig.fields = [];
        sourceConfig.queryConfig.groupBy = [];
        this.selectedDataset = undefined;
    }

    private loadMeasurement(
        measure$: Observable<DatasetMetadata>,
        resetQueryConfig: boolean,
        refreshData: boolean,
    ): void {
        measure$.subscribe(measure =>
            this.applySelectedMeasurement(
                measure,
                resetQueryConfig,
                refreshData,
            ),
        );
    }

    private applySelectedMeasurement(
        measure: DatasetMetadata,
        resetQueryConfig: boolean,
        refreshData: boolean,
    ): void {
        const sourceConfig = this.sourceConfig;
        if (!sourceConfig) {
            return;
        }

        this.dataLakeMeasure = measure;
        this.dataLakeMeasureChange.emit(measure);
        sourceConfig.datasetId = measure.elementId;
        sourceConfig.measureName = measure.measureName;
        sourceConfig.measure = measure;
        this.selectedDataset = this.findDatasetSummary(measure.elementId);

        if (!resetQueryConfig) {
            return;
        }

        this.pendingDatasetRefresh = refreshData;
        sourceConfig.queryConfig.fields = [];
        if (this.fieldSelectionPanel) {
            this.fieldSelectionPanel.applyDefaultFields();
        }

        sourceConfig.queryConfig.groupBy = [];
        if (this.groupSelectionPanel) {
            this.groupSelectionPanel.applyDefaultFields();
        }

        if (refreshData && this.fieldSelectionPanel) {
            this.scheduleDataRefresh();
        }
    }

    private syncCurrentMeasure(): void {
        if (this.sourceConfig?.measure) {
            this.dataLakeMeasure = this.sourceConfig.measure;
            this.dataLakeMeasureChange.emit(this.sourceConfig.measure);
        }
        this.syncSelectedDatasetSummary();
    }

    private syncSelectedDatasetSummary(): void {
        if (this.sourceConfig?.measureName) {
            this.selectedDataset = this.findDatasetSummary(
                getSourceConfigDatasetIdentifier(this.sourceConfig),
            );
        }
    }

    /** Dataset names cannot equal a dataset ID, so matching both is unambiguous. */
    private findDatasetSummary(
        datasetIdOrName: string,
    ): DatasetSummaryDto | undefined {
        return (
            this.availableDatasets.find(
                dataset => dataset.elementId === datasetIdOrName,
            ) ??
            this.availableDatasets.find(
                dataset => dataset.measureName === datasetIdOrName,
            )
        );
    }

    changeDataAggregation() {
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
                selectedFilters: [],
                resultLabelOverrides: {},
                limit: 100,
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
        if (defaultWidgetCreated || this.pendingDatasetRefresh) {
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

    private scheduleDataRefresh(): void {
        this.pendingDatasetRefresh = false;
        clearTimeout(this.dataRefreshTimeout);
        this.dataRefreshTimeout = setTimeout(() => this.triggerDataRefresh());
    }

    toggleExpandFieldsDataSource() {
        this.expandFieldsDataSource = !this.expandFieldsDataSource;
    }

    toggleExpandFieldsQuery() {
        this.expandFieldsQuery = !this.expandFieldsQuery;
    }

    navigateToConnect(): void {
        this.router.navigate(['connect']);
    }

    navigateToPipelines(): void {
        this.router.navigate(['pipelines']);
    }
}
