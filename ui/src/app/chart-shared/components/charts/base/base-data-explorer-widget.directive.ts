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
    Directive,
    EventEmitter,
    HostBinding,
    inject,
    Input,
    OnInit,
    Output,
} from '@angular/core';
import { ChartConfigurationService } from '../../../services/chart-configuration.service';
import {
    ClientDashboardItem,
    DataExplorerDataConfig,
    DataExplorerField,
    DataExplorerWidgetModel,
    SpLogMessage,
    SpQueryResult,
    TimeSettings,
} from '@streampipes/platform-services';
import { ResizeService } from '../../../services/resize.service';
import {
    BaseWidgetData,
    DashboardChartOverrides,
    FieldProvider,
    ObservableGenerator,
} from '../../../models/dataview-dashboard.model';
import { EMPTY, Observable, Subject, Subscription, zip } from 'rxjs';
import { ChartFieldProviderService } from '../../../services/chart-field-provider.service';
import { catchError, exhaustMap, finalize, switchMap } from 'rxjs/operators';
import { ChartRegistry } from '../../../registry/chart-registry.service';
import { SpFieldUpdateService } from '../../../services/field-update.service';
import {
    NameChangeService,
    TimeSelectionService,
} from '@streampipes/shared-ui';
import { WidgetSize } from '../../../models/dataset.model';

@Directive()
export abstract class BaseDataExplorerWidgetDirective<
    T extends DataExplorerWidgetModel,
>
    implements BaseWidgetData<T>, OnInit
{
    private static TOO_MUCH_DATA_PARAMETER = 10000;

    @Output()
    removeWidgetCallback: EventEmitter<boolean> = new EventEmitter();

    @Output()
    timerCallback: EventEmitter<boolean> = new EventEmitter();

    @Output()
    errorCallback: EventEmitter<SpLogMessage> =
        new EventEmitter<SpLogMessage>();

    @Output()
    dataReceivedCallback: EventEmitter<SpQueryResult[]> = new EventEmitter<
        SpQueryResult[]
    >();

    @Input() editMode: boolean;
    @Input() kioskMode: boolean;
    @Input() dataViewMode: boolean;
    @Input() observableGenerator: ObservableGenerator;

    @Input() timeSettings: TimeSettings;

    @Input()
    previewMode = false;

    @Input()
    deferInitialDataLoad = false;

    @Input()
    gridMode = true;

    @Input() dataViewDashboardItem: ClientDashboardItem;
    @Input() dataExplorerWidget: T;
    @Input() dashboardChartOverrides: DashboardChartOverrides = {};

    @Input()
    widgetIndex: number;

    @HostBinding('class') className = 'h-100';

    @Input()
    initialSize: WidgetSize;

    currentWidth: number;
    currentHeight: number;

    public selectedProperties: string[];

    public showNoDataInDateRange: boolean;
    public showData: boolean;
    public showIsLoadingData: boolean;
    public showTooMuchData: boolean;
    public showInvalidConfiguration = false;
    public amountOfTooMuchEvents: number;

    fieldProvider: FieldProvider;

    widgetConfiguration$: Subscription;
    resize$: Subscription;
    timeSelection$: Subscription;
    nameChange$: Subscription;

    viewModeRequestQueue$: Subject<Observable<SpQueryResult>[]> = new Subject<
        Observable<SpQueryResult>[]
    >();
    latestRequestQueue$: Subject<Observable<SpQueryResult>[]> = new Subject<
        Observable<SpQueryResult>[]
    >();
    requestQueueSubscriptions = new Subscription();
    viewModeRequestInProgress = false;

    protected widgetConfigurationService = inject(ChartConfigurationService);
    protected resizeService = inject(ResizeService);
    protected timeSelectionService = inject(TimeSelectionService);
    protected nameChangeService = inject(NameChangeService);
    protected widgetRegistryService = inject(ChartRegistry);
    protected fieldUpdateService = inject(SpFieldUpdateService);
    public fieldService = inject(ChartFieldProviderService);

    /**
     * Fields stored in a chart configuration may predate newer field
     * characteristics (such as the integer flag); the field list derived from
     * the current schema is the authoritative description.
     */
    protected resolveField(
        field: DataExplorerField | undefined,
    ): DataExplorerField | undefined {
        if (!field) {
            return undefined;
        }
        return (
            this.fieldProvider?.allFields.find(
                candidate =>
                    candidate.fullDbName === field.fullDbName &&
                    candidate.sourceIndex === field.sourceIndex,
            ) ?? field
        );
    }

    ngOnInit(): void {
        this.currentWidth = this.initialSize.width;
        this.currentHeight = this.initialSize.height;
        this.showData = true;
        const sourceConfigs = this.dataExplorerWidget.dataConfig.sourceConfigs;
        this.fieldProvider =
            this.fieldService.generateFieldLists(sourceConfigs);

        this.initializeRequestQueues();

        this.widgetConfiguration$ =
            this.widgetConfigurationService.configurationChangedSubject.subscribe(
                refreshMessage => {
                    if (refreshMessage.refreshData) {
                        const previous = this.fieldProvider.allFields;
                        this.fieldProvider =
                            this.fieldService.generateFieldLists(sourceConfigs);
                        // Undo already restored the chart's exact column and series selections.
                        if (refreshMessage.datasetChange !== 'restore') {
                            const current = this.fieldProvider.allFields;
                            this.handleUpdatedFields(
                                this.fieldService.getAddedFields(
                                    previous,
                                    current,
                                ),
                                this.fieldService.getRemovedFields(
                                    previous,
                                    current,
                                ),
                            );
                        }
                        this.updateData();
                    }
                    if (refreshMessage.refreshView) {
                        this.refreshView();
                    }
                },
            );
        if (!this.previewMode) {
            this.resize$ = this.resizeService.resizeSubject.subscribe(info => {
                if (
                    this.dataViewMode ||
                    info.widgetId === this.dataViewDashboardItem.id
                ) {
                    this.currentWidth = info.width;
                    this.currentHeight = info.height;
                    this.onResize(info.width, info.height);
                }
            });
        }
        this.timeSelection$ =
            this.timeSelectionService.timeSelectionChangeSubject.subscribe(
                widgetTimeSettings => {
                    if (
                        widgetTimeSettings.widgetIndex === undefined ||
                        widgetTimeSettings.widgetIndex === this.widgetIndex
                    ) {
                        if (widgetTimeSettings.timeSettings) {
                            this.timeSettings = widgetTimeSettings.timeSettings;
                        } else {
                            this.timeSelectionService.updateTimeSettings(
                                this.timeSelectionService
                                    .defaultQuickTimeSelections,
                                this.timeSettings,
                                new Date(),
                            );
                        }
                        this.updateData();
                    }
                },
            );
        this.nameChange$ = this.nameChangeService.nameChangeSubject.subscribe(
            data => {
                if (this.dataViewDashboardItem.id == data.id) {
                    this.dataViewDashboardItem.name = data.name;
                }
            },
        );

        if (!this.deferInitialDataLoad) {
            this.updateData();
        }
    }

    public cleanupSubscriptions(): void {
        this.widgetConfiguration$?.unsubscribe();
        this.resize$?.unsubscribe();
        this.timeSelection$.unsubscribe();
        this.nameChange$.unsubscribe();
        this.requestQueueSubscriptions.unsubscribe();
        this.viewModeRequestQueue$?.unsubscribe();
        this.latestRequestQueue$?.unsubscribe();
    }

    public setShownComponents(
        showNoDataInDateRange: boolean,
        showData: boolean,
        showIsLoadingData: boolean,
        showTooMuchData: boolean = false,
    ) {
        this.showNoDataInDateRange = showNoDataInDateRange;
        this.showData = showData;
        this.showIsLoadingData = showIsLoadingData;
        this.showTooMuchData = showTooMuchData;
    }

    public updateData(includeTooMuchEventsParameter: boolean = true) {
        if (
            !this.shouldUseLatestRequestStrategy() &&
            this.viewModeRequestInProgress
        ) {
            return;
        }
        this.beforeDataFetched();
        this.loadData(includeTooMuchEventsParameter);
    }

    private loadData(includeTooMuchEventsParameter: boolean) {
        const observables = this.makeDataRequest(includeTooMuchEventsParameter);
        this.timerCallback.emit(true);
        this.getRequestQueue().next(observables);
    }

    private makeDataRequest(
        includeTooMuchEventsParameter: boolean,
    ): Observable<SpQueryResult>[] {
        const returnCompleteResult =
            includeTooMuchEventsParameter &&
            !this.dataExplorerWidget.dataConfig.ignoreTooMuchDataWarning;
        return this.observableGenerator.generateObservables(
            this.timeSettings.startTime,
            this.timeSettings.endTime,
            this.dataExplorerWidget.dataConfig as DataExplorerDataConfig,
            this.dataExplorerWidget.elementId,
            returnCompleteResult
                ? BaseDataExplorerWidgetDirective.TOO_MUCH_DATA_PARAMETER
                : undefined,
        );
    }

    private getRequestQueue(): Subject<Observable<SpQueryResult>[]> {
        return this.shouldUseLatestRequestStrategy()
            ? this.latestRequestQueue$
            : this.viewModeRequestQueue$;
    }

    private shouldUseLatestRequestStrategy(): boolean {
        return this.dataViewMode && this.editMode;
    }

    private initializeRequestQueues(): void {
        this.requestQueueSubscriptions.add(
            this.viewModeRequestQueue$
                .pipe(
                    exhaustMap(observables =>
                        this.executeDataRequest(observables, true),
                    ),
                )
                .subscribe(results => this.handleDataRequestResult(results)),
        );

        this.requestQueueSubscriptions.add(
            this.latestRequestQueue$
                .pipe(
                    switchMap(observables =>
                        this.executeDataRequest(observables, false),
                    ),
                )
                .subscribe(results => this.handleDataRequestResult(results)),
        );
    }

    private executeDataRequest(
        observables: Observable<SpQueryResult>[],
        trackViewModeRequest: boolean,
    ): Observable<SpQueryResult[]> {
        if (trackViewModeRequest) {
            this.viewModeRequestInProgress = true;
        }
        this.errorCallback.emit(undefined);
        return zip(...observables).pipe(
            catchError(err => {
                this.timerCallback.emit(false);
                this.errorCallback.emit(err.error);
                this.dataReceivedCallback.emit([]);
                return EMPTY;
            }),
            finalize(() => {
                if (trackViewModeRequest) {
                    this.viewModeRequestInProgress = false;
                }
            }),
        );
    }

    private handleDataRequestResult(results: SpQueryResult[]): void {
        results.forEach((result, index) => (result.sourceIndex = index));
        this.timerCallback.emit(false);
        setTimeout(() => {
            this.validateReceivedData(results);
        });
    }

    validateReceivedData(spQueryResults: SpQueryResult[]) {
        const spQueryResult = spQueryResults[0];

        if (spQueryResult.total === 0) {
            this.dataReceivedCallback.emit([]);
            this.setShownComponents(true, false, false, false);
        } else if (spQueryResult['spQueryStatus'] === 'TOO_MUCH_DATA') {
            this.amountOfTooMuchEvents = spQueryResult.total;
            this.dataReceivedCallback.emit([]);
            this.setShownComponents(false, false, false, true);
        } else {
            this.dataReceivedCallback.emit(spQueryResults);
            this.onDataReceived(spQueryResults);
        }
    }

    loadDataWithTooManyEvents() {
        this.updateData(false);
    }

    getColumnIndex(field: DataExplorerField, data: SpQueryResult) {
        return data.headers.indexOf(field.fullDbName);
    }

    public abstract refreshView(): void;

    public abstract beforeDataFetched(): void;

    public abstract onDataReceived(spQueryResult: SpQueryResult[]): void;

    public abstract onResize(width: number, height: number): void;

    protected abstract handleUpdatedFields(
        addedFields: DataExplorerField[],
        removedFields: DataExplorerField[],
    ): void;
}
