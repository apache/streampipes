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
    computed,
    DestroyRef,
    inject,
    Input,
    signal,
    viewChild,
    ChangeDetectionStrategy,
} from '@angular/core';
import { toSignal, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
    FormBuilder,
    FormsModule,
    ReactiveFormsModule,
    Validators,
} from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatDivider } from '@angular/material/divider';
import { MatFormField } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatStep, MatStepLabel, MatStepper } from '@angular/material/stepper';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import {
    CsvImportColumn,
    CsvImportConfiguration,
    CsvImportJobStatus,
    CsvImportPreviewRequest,
    CsvImportPreviewResult,
    CsvImportRequest,
    CsvImportResult,
    CsvImportSchemaIssue,
    CsvImportSchemaValidationRequest,
    CsvImportSchemaValidationResult,
    CsvImportTarget,
    CsvImportValidationMessage,
    CsvRuntimeType,
    DataType,
    DatalakeRestService,
    EventPropertyPrimitive,
    SemanticType,
} from '@streampipes/platform-services';
import {
    DialogRef,
    FormFieldComponent,
    FileDropComponent,
    SearchSelectComponent,
    SplitSectionComponent,
    SpSpinnerComponent,
} from '@streampipes/shared-ui';
import { startWith, Subscription, switchMap, timer } from 'rxjs';
import {
    CsvImportColumnModel,
    CsvImportColumnRole,
    CsvImportExistingDataset,
} from './csv-import.model';
import { CsvImportPreviewTableComponent } from './csv-import-preview-table/csv-import-preview-table.component';
import { CsvImportUploadStateComponent } from './csv-import-upload-state/csv-import-upload-state.component';

@Component({
    selector: 'sp-csv-import-dialog',
    templateUrl: './csv-import-dialog.component.html',
    styleUrls: ['./csv-import-dialog.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FormsModule,
        ReactiveFormsModule,
        MatButton,
        MatCheckbox,
        FormFieldComponent,
        FileDropComponent,
        SearchSelectComponent,
        SplitSectionComponent,
        MatFormField,
        MatInput,
        MatSelect,
        MatOption,
        MatDivider,
        SpSpinnerComponent,
        MatStepper,
        MatStep,
        MatStepLabel,
        TranslatePipe,
        CsvImportPreviewTableComponent,
        CsvImportUploadStateComponent,
    ],
})
export class CsvImportDialogComponent {
    /** The existing datasets; the import targets the element ID, the name is shown. */
    @Input()
    set existingDatasets(datasets: CsvImportExistingDataset[]) {
        this.datasetIdsByName = new Map(
            datasets.map(dataset => [dataset.name, dataset.elementId]),
        );
        this.measurementNames = datasets.map(dataset => dataset.name);
    }

    measurementNames: string[] = [];
    private datasetIdsByName = new Map<string, string>();

    readonly stepper = viewChild<MatStepper>('csvImportStepper');

    private readonly fb = inject(FormBuilder);
    private readonly dialogRef = inject(DialogRef<CsvImportDialogComponent>);
    private readonly datalakeRestService = inject(DatalakeRestService);
    private readonly destroyRef = inject(DestroyRef);
    private readonly translateService = inject(TranslateService);

    private previewReloadTimeout?: ReturnType<typeof setTimeout>;
    private schemaValidationTimeout?: ReturnType<typeof setTimeout>;
    private importPollingSubscription?: Subscription;

    readonly selectedFile = signal<File | undefined>(undefined);
    readonly uploadId = signal<string | undefined>(undefined);
    readonly fileName = signal('');
    readonly timestampFormat = signal('');
    readonly previewResult = signal<CsvImportPreviewResult | undefined>(
        undefined,
    );
    readonly schemaValidationResult = signal<
        CsvImportSchemaValidationResult | undefined
    >(undefined);
    readonly importResult = signal<CsvImportResult | undefined>(undefined);
    readonly importJobId = signal<string | undefined>(undefined);
    readonly importProcessedRows = signal(0);
    readonly importTotalRows = signal(0);
    readonly columnModels = signal<CsvImportColumnModel[]>([]);
    readonly previewLoading = signal(false);
    readonly importLoading = signal(false);
    readonly localMessages = signal<CsvImportValidationMessage[]>([]);
    readonly uploadMessages = signal<CsvImportValidationMessage[]>([]);

    readonly parseForm = this.fb.group({
        delimiter: [',' as ',' | ';' | '|' | '\\t', Validators.required],
        decimalSeparator: ['.' as ',' | '.', Validators.required],
        hasHeader: [true, Validators.required],
    });

    readonly targetForm = this.fb.group({
        mode: ['NEW', Validators.required],
        newMeasurementName: [''],
        existingMeasurementName: [''],
    });

    private readonly parseFormValue = toSignal(
        this.parseForm.valueChanges.pipe(
            startWith(this.parseForm.getRawValue()),
        ),
        { initialValue: this.parseForm.getRawValue() },
    );

    private readonly targetFormValue = toSignal(
        this.targetForm.valueChanges.pipe(
            startWith(this.targetForm.getRawValue()),
        ),
        { initialValue: this.targetForm.getRawValue() },
    );

    readonly topMessages = computed(() => [
        ...(this.previewResult()?.validationMessages?.filter(
            message =>
                message.field !== 'columns' &&
                message.field !== 'timestampColumn' &&
                message.field !== 'schemaDetails',
        ) ?? []),
        ...this.localMessages(),
    ]);

    readonly hasPreview = computed(() => !!this.previewResult());
    readonly hasImportResult = computed(
        () => !!this.importResult()?.measurementName,
    );
    readonly previewRows = computed(
        () => this.previewResult()?.previewRows ?? [],
    );
    readonly targetMode = computed(
        () => this.targetFormValue().mode as 'NEW' | 'EXISTING',
    );
    readonly selectedTimestampColumn = computed(
        () =>
            this.columnModels().find(model =>
                SemanticType.isTimestamp(model.eventProperty),
            )?.column.runtimeName,
    );
    readonly canProceedToConfiguration = computed(
        () => this.isTargetValid() && !!this.selectedFile(),
    );
    readonly currentTarget = computed<CsvImportTarget | undefined>(() => {
        const formValue = this.targetFormValue();

        if (this.targetMode() === 'NEW') {
            const measurementName = formValue.newMeasurementName?.trim();
            return measurementName
                ? { mode: 'NEW', measurementName }
                : undefined;
        }

        const measurementName = formValue.existingMeasurementName?.trim();
        return measurementName
            ? {
                  mode: 'EXISTING',
                  measurementName,
                  datasetId: this.datasetIdsByName.get(measurementName),
              }
            : undefined;
    });

    readonly canImport = computed(
        () =>
            this.previewResult()?.valid === true &&
            !!this.currentTarget() &&
            !!this.selectedTimestampColumn() &&
            (this.targetMode() !== 'EXISTING' ||
                this.schemaValidationResult()?.valid === true),
    );

    readonly showTimestampWarning = computed(
        () => this.hasPreview() && !this.selectedTimestampColumn(),
    );
    readonly isTargetValid = computed(
        () => this.validateLocalTarget().length === 0,
    );
    private readonly schemaIssues = computed(() =>
        this.targetMode() === 'EXISTING'
            ? (this.schemaValidationResult()?.issues ?? [])
            : [],
    );
    /** CSV columns that the existing dataset does not have; they can only be ignored. */
    readonly unknownColumns = computed(() =>
        this.schemaIssues()
            .filter(issue => issue.type === 'COLUMN_NAME_MISMATCH')
            .map(issue => issue.columnName),
    );
    readonly schemaMismatchDetails = computed(() =>
        this.schemaIssues()
            .filter(issue => issue.type !== 'COLUMN_NAME_MISMATCH')
            .map(issue => this.toSchemaIssueText(issue)),
    );
    readonly hasSchemaMismatch = computed(
        () => this.schemaMismatchDetails().length > 0,
    );
    readonly schemaMismatchSummary = computed(
        () => 'Imported columns must match the existing measurement schema.',
    );

    private readonly currentCsvConfig = computed<CsvImportConfiguration>(() => {
        const formValue = this.parseFormValue();

        return {
            delimiter: formValue.delimiter ?? ',',
            decimalSeparator: (formValue.decimalSeparator as ',' | '.') ?? '.',
            hasHeader: formValue.hasHeader ?? true,
            timestampFormat: this.timestampFormat().trim() || undefined,
        };
    });

    constructor() {
        this.parseForm.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
            this.invalidatePreview();
            if (this.stepper()?.selectedIndex === 1) {
                this.schedulePreviewReload();
            }
        });

        this.targetForm.controls.mode.valueChanges
            .pipe(takeUntilDestroyed())
            .subscribe(mode => {
                if (mode === 'NEW') {
                    this.targetForm.controls.existingMeasurementName.setValue(
                        '',
                    );
                } else {
                    this.targetForm.controls.newMeasurementName.setValue('');
                }

                this.invalidatePreview();
            });

        this.targetForm.controls.newMeasurementName.valueChanges
            .pipe(takeUntilDestroyed())
            .subscribe(() => {
                this.invalidatePreview();
                if (this.stepper()?.selectedIndex === 1) {
                    this.schedulePreviewReload();
                }
            });

        this.targetForm.controls.existingMeasurementName.valueChanges
            .pipe(takeUntilDestroyed())
            .subscribe(() => {
                this.invalidatePreview();
                if (this.stepper()?.selectedIndex === 1) {
                    this.schedulePreviewReload();
                }
            });

        this.destroyRef.onDestroy(() => {
            this.stopImportPolling();
        });
    }

    onFileSelected(event: Event): void {
        const input = event.target as HTMLInputElement;
        this.selectFile(input.files?.[0]);
    }

    selectFile(file: File | undefined): void {
        if (!file) {
            return;
        }

        this.fileName.set(file.name);
        this.selectedFile.set(file);
        this.uploadId.set(undefined);
        this.timestampFormat.set('');
        this.invalidatePreview();
    }

    onExistingMeasurementChange(
        measurementName: string | string[] | undefined,
    ): void {
        this.targetForm.controls.existingMeasurementName.setValue(
            typeof measurementName === 'string' ? measurementName : '',
        );
    }

    nextStep(): void {
        if (this.stepper()?.selectedIndex !== 0) {
            return;
        }

        if (!this.canProceedToConfiguration()) {
            const messages = this.validateLocalTarget();
            if (!this.selectedFile()) {
                messages.push({
                    field: 'file',
                    message: 'Please select a CSV file first.',
                });
            }
            this.localMessages.set(messages);
            return;
        }

        this.stepper()?.next();
        this.loadPreview();
    }

    previousStep(): void {
        this.stepper()?.previous();
    }

    startUpload(): void {
        this.uploadMessages.set([]);

        const messages = this.validateLocalTarget();
        if (!this.selectedTimestampColumn()) {
            messages.push({
                field: 'timestampColumn',
                message: 'Please select exactly one timestamp column.',
            });
        }

        this.localMessages.set(messages);
        if (messages.length > 0 || !this.canImport()) {
            return;
        }

        this.stepper()?.next();
        this.importData();
    }

    loadPreview(): void {
        this.localMessages.set([]);
        this.clearImportResult();

        if (!this.isTargetValid() || !this.currentTarget()) {
            this.localMessages.set([
                {
                    field: 'target.measurementName',
                    message:
                        'Please complete the target dataset selection first.',
                },
            ]);
            return;
        }

        if (!this.selectedFile() && !this.uploadId()) {
            this.localMessages.set([
                {
                    field: 'file',
                    message: 'Please select a CSV file first.',
                },
            ]);
            return;
        }

        this.previewLoading.set(true);
        const useMultipartUpload = !!this.selectedFile() && !this.uploadId();

        this.datalakeRestService
            .previewImport(
                this.buildPreviewRequest(this.currentTarget()),
                useMultipartUpload ? this.selectedFile() : undefined,
            )
            .subscribe({
                next: preview => {
                    this.previewResult.set(preview);
                    this.uploadId.set(preview.uploadId ?? this.uploadId());
                    this.columnModels.set(
                        preview.columns.map(column =>
                            this.toColumnModel(column),
                        ),
                    );
                    this.schemaValidationResult.set(undefined);
                    this.previewLoading.set(false);
                    this.validateSchema();
                },
                error: error => {
                    this.previewLoading.set(false);
                    this.previewResult.set(undefined);
                    this.schemaValidationResult.set(undefined);
                    this.localMessages.set([
                        {
                            field: 'preview',
                            message:
                                error?.error?.message ??
                                'Preview could not be generated.',
                        },
                    ]);
                },
            });
    }

    setColumnType(model: CsvImportColumnModel, type: CsvRuntimeType): void {
        model.eventProperty.runtimeType = this.toRuntimeType(type);
        model.column.runtimeType = type;

        if (this.isTimestampColumn(model)) {
            model.eventProperty.runtimeType = DataType.LONG;
            model.column.runtimeType = 'LONG';
        }

        this.syncColumn(model);
        this.columnModels.update(models => [...models]);
        this.scheduleSchemaValidation();
    }

    setColumnRole(
        model: CsvImportColumnModel,
        role: CsvImportColumnRole,
    ): void {
        if (role === 'TIMESTAMP') {
            this.columnModels().forEach(other => {
                if (SemanticType.isTimestamp(other.eventProperty)) {
                    other.eventProperty.semanticType = undefined;
                    if (
                        other.eventProperty.propertyScope === 'HEADER_PROPERTY'
                    ) {
                        other.eventProperty.propertyScope =
                            'MEASUREMENT_PROPERTY';
                    }
                    if (other.column.inferredType) {
                        other.eventProperty.runtimeType = this.toRuntimeType(
                            other.column.inferredType,
                        );
                    }
                    this.syncColumn(other);
                }
            });

            model.eventProperty.semanticType = SemanticType.TIMESTAMP;
            model.eventProperty.propertyScope = 'HEADER_PROPERTY';
            model.eventProperty.runtimeType = DataType.LONG;
            model.column.runtimeType = 'LONG';
        } else {
            model.eventProperty.semanticType = undefined;
            model.eventProperty.propertyScope = role;
            model.eventProperty.runtimeType = this.toRuntimeType(
                model.column.runtimeType ||
                    model.column.inferredType ||
                    'STRING',
            );
        }

        this.syncColumn(model);
        this.columnModels.update(models => [...models]);
        this.scheduleSchemaValidation();
    }

    setColumnIgnored(model: CsvImportColumnModel, ignored: boolean): void {
        if (ignored && this.isTimestampColumn(model)) {
            return;
        }

        model.column.ignored = ignored;
        this.columnModels.update(models => [...models]);
        this.scheduleSchemaValidation();
    }

    ignoreColumns(runtimeNames: string[]): void {
        this.columnModels()
            .filter(
                model =>
                    runtimeNames.includes(model.column.runtimeName) &&
                    !this.isTimestampColumn(model),
            )
            .forEach(model => (model.column.ignored = true));
        this.columnModels.update(models => [...models]);
        this.scheduleSchemaValidation();
    }

    updateTimestampFormat(timestampFormat: string): void {
        this.timestampFormat.set(timestampFormat);
        this.scheduleSchemaValidation();
    }

    importData(): void {
        const messages = this.validateLocalTarget();
        this.uploadMessages.set([]);

        if (!this.selectedTimestampColumn()) {
            messages.push({
                field: 'timestampColumn',
                message: 'Please select exactly one timestamp column.',
            });
        }

        this.localMessages.set(messages);
        if (messages.length > 0) {
            return;
        }

        this.importLoading.set(true);
        this.importProcessedRows.set(0);
        this.importTotalRows.set(this.previewResult()?.totalRows ?? 0);
        this.datalakeRestService
            .importCsvData(this.buildImportRequest())
            .subscribe({
                next: result => {
                    this.importJobId.set(result.jobId);
                    this.pollImportStatus(result.jobId);
                },
                error: error => {
                    this.importLoading.set(false);
                    const result = error?.error as CsvImportResult | undefined;
                    this.importResult.set(result);
                    this.uploadMessages.set(
                        result?.validationMessages?.length
                            ? result.validationMessages
                            : [
                                  {
                                      field: 'import',
                                      message:
                                          error?.error?.message ??
                                          this.translateService.instant(
                                              'The CSV import failed.',
                                          ),
                                  },
                              ],
                    );
                },
            });
    }

    close(refresh = false): void {
        this.stopImportPolling();
        this.dialogRef.close(refresh);
    }

    private buildPreviewRequest(
        target?: CsvImportTarget,
    ): CsvImportPreviewRequest {
        return {
            uploadId: this.uploadId(),
            fileName: this.fileName(),
            csvConfig: this.currentCsvConfig(),
            target,
        };
    }

    private buildImportRequest(): CsvImportRequest {
        return {
            uploadId: this.uploadId(),
            csvConfig: this.currentCsvConfig(),
            target: this.currentTarget()!,
            timestampColumn: this.selectedTimestampColumn()!,
            columns: this.columnModels().map(model => model.column),
        };
    }

    private buildSchemaValidationRequest():
        CsvImportSchemaValidationRequest | undefined {
        if (!this.currentTarget() || !this.selectedTimestampColumn()) {
            return undefined;
        }

        return {
            target: this.currentTarget()!,
            timestampColumn: this.selectedTimestampColumn()!,
            columns: this.columnModels().map(model => model.column),
        };
    }

    private validateLocalTarget(): CsvImportValidationMessage[] {
        const messages: CsvImportValidationMessage[] = [];
        const targetFormValue = this.targetFormValue();

        if (this.targetMode() === 'NEW') {
            const name = targetFormValue.newMeasurementName?.trim();

            if (!name) {
                messages.push({
                    field: 'target.measurementName',
                    message: 'Please provide a new dataset name.',
                });
            } else if (this.measurementNames.includes(name)) {
                messages.push({
                    field: 'target.measurementName',
                    message: 'A dataset with this name already exists.',
                });
            }
        } else if (!targetFormValue.existingMeasurementName) {
            messages.push({
                field: 'target.measurementName',
                message: 'Please select an existing dataset.',
            });
        }

        return messages;
    }

    private toColumnModel(column: CsvImportColumn): CsvImportColumnModel {
        const sourceType =
            column.runtimeType || column.inferredType || 'STRING';
        const initialType =
            this.targetMode() === 'EXISTING'
                ? this.toSupportedColumnType(sourceType)
                : this.toDefaultColumnType(sourceType);
        const property = new EventPropertyPrimitive();
        property['@class'] =
            'org.apache.streampipes.model.schema.EventPropertyPrimitive';
        property.runtimeName = column.runtimeName;
        property.runtimeType = this.toRuntimeType(initialType);

        if (column.propertyScope && this.targetMode() === 'EXISTING') {
            property.propertyScope = column.propertyScope;
            property.semanticType = column.semanticType;
        } else {
            property.propertyScope = 'MEASUREMENT_PROPERTY';
            property.semanticType = undefined;
        }
        property.label = column.label || '';
        property.description = column.description || '';
        property.additionalMetadata = {};

        return {
            column: {
                ...column,
                propertyScope: column.propertyScope ?? 'MEASUREMENT_PROPERTY',
                runtimeType: initialType,
                semanticType: column.semanticType || undefined,
            },
            eventProperty: property,
        };
    }

    private syncColumn(model: CsvImportColumnModel): void {
        model.column.runtimeName = model.eventProperty.runtimeName;
        model.column.runtimeType = this.fromRuntimeType(
            model.eventProperty.runtimeType,
        );
        model.column.propertyScope = model.eventProperty.propertyScope;
        model.column.semanticType = model.eventProperty.semanticType;
        model.column.label = model.eventProperty.label;
        model.column.description = model.eventProperty.description;
    }

    private isTimestampColumn(model: CsvImportColumnModel): boolean {
        return SemanticType.isTimestamp(model.eventProperty);
    }

    private toRuntimeType(type: string): string {
        switch (type) {
            case 'BOOLEAN':
                return DataType.BOOLEAN;
            case 'INTEGER':
                return DataType.INTEGER;
            case 'LONG':
                return DataType.LONG;
            case 'FLOAT':
                return DataType.FLOAT;
            case 'DOUBLE':
                return DataType.DOUBLE;
            default:
                return DataType.STRING;
        }
    }

    private fromRuntimeType(type: string): CsvRuntimeType {
        if (type === DataType.BOOLEAN) {
            return 'BOOLEAN';
        } else if (type === DataType.INTEGER) {
            return 'INTEGER';
        } else if (type === DataType.LONG) {
            return 'LONG';
        } else if (type === DataType.FLOAT) {
            return 'FLOAT';
        } else if (type === DataType.DOUBLE) {
            return 'DOUBLE';
        }
        return 'STRING';
    }

    private toDefaultColumnType(type: string): CsvRuntimeType {
        if (type === 'BOOLEAN') {
            return 'BOOLEAN';
        } else if (type === 'STRING') {
            return 'STRING';
        }
        return 'FLOAT';
    }

    private toSupportedColumnType(type: string): CsvRuntimeType {
        switch (type) {
            case 'BOOLEAN':
            case 'INTEGER':
            case 'LONG':
            case 'FLOAT':
            case 'DOUBLE':
                return type;
            default:
                return 'STRING';
        }
    }

    private invalidatePreview(): void {
        if (this.previewReloadTimeout) {
            clearTimeout(this.previewReloadTimeout);
        }

        if (this.schemaValidationTimeout) {
            clearTimeout(this.schemaValidationTimeout);
        }

        this.previewResult.set(undefined);
        this.schemaValidationResult.set(undefined);
        this.columnModels.set([]);
        this.clearImportResult();
    }

    private clearImportResult(): void {
        this.stopImportPolling();
        this.importResult.set(undefined);
        this.importJobId.set(undefined);
        this.importProcessedRows.set(0);
        this.importTotalRows.set(0);
        this.uploadMessages.set([]);
    }

    private pollImportStatus(jobId: string): void {
        this.stopImportPolling();
        this.importPollingSubscription = timer(0, 1000)
            .pipe(
                switchMap(() =>
                    this.datalakeRestService.getCsvImportJobStatus(jobId),
                ),
            )
            .subscribe({
                next: status => this.handleImportStatus(status),
                error: error => {
                    this.importLoading.set(false);
                    this.stopImportPolling();
                    this.uploadMessages.set([
                        {
                            field: 'import',
                            message:
                                error?.error?.message ??
                                this.translateService.instant(
                                    'CSV import status could not be loaded.',
                                ),
                        },
                    ]);
                },
            });
    }

    private handleImportStatus(status: CsvImportJobStatus): void {
        this.importProcessedRows.set(status.processedRows);
        this.importTotalRows.set(status.totalRows);

        if (status.state === 'RUNNING') {
            return;
        }

        this.importLoading.set(false);
        this.stopImportPolling();

        if (status.state === 'SUCCEEDED' && status.result) {
            this.importResult.set(status.result);
        } else {
            this.uploadMessages.set(
                status.validationMessages?.length
                    ? status.validationMessages
                    : [
                          {
                              field: 'import',
                              message: this.translateService.instant(
                                  'The CSV import failed.',
                              ),
                          },
                      ],
            );
        }
    }

    private stopImportPolling(): void {
        this.importPollingSubscription?.unsubscribe();
        this.importPollingSubscription = undefined;
    }

    private schedulePreviewReload(): void {
        if (!this.currentTarget() || this.previewLoading()) {
            return;
        }

        if (!this.selectedFile() && !this.uploadId()) {
            return;
        }

        if (this.previewReloadTimeout) {
            clearTimeout(this.previewReloadTimeout);
        }

        this.previewReloadTimeout = setTimeout(() => {
            this.loadPreview();
        }, 250);
    }

    private validateSchema(): void {
        const request = this.buildSchemaValidationRequest();
        if (!request) {
            this.schemaValidationResult.set(undefined);
            return;
        }

        this.datalakeRestService.validateImportSchema(request).subscribe({
            next: result => {
                this.schemaValidationResult.set(result);
            },
            error: error => {
                const result = error?.error as
                    CsvImportSchemaValidationResult | undefined;

                if (
                    result?.validationMessages?.length ||
                    result?.issues?.length
                ) {
                    this.schemaValidationResult.set(result);
                } else {
                    this.schemaValidationResult.set({
                        valid: false,
                        validationMessages: [
                            {
                                field: 'columns',
                                message:
                                    'Schema validation could not be completed.',
                            },
                        ],
                        issues: [],
                    });
                }
            },
        });
    }

    private scheduleSchemaValidation(): void {
        if (
            !this.hasPreview() ||
            this.targetMode() !== 'EXISTING' ||
            !this.selectedTimestampColumn()
        ) {
            this.schemaValidationResult.set(undefined);
            return;
        }

        if (this.schemaValidationTimeout) {
            clearTimeout(this.schemaValidationTimeout);
        }

        this.schemaValidationTimeout = setTimeout(() => {
            this.validateSchema();
        }, 250);
    }

    private toSchemaIssueText(issue: CsvImportSchemaIssue): string {
        switch (issue.type) {
            case 'TIMESTAMP_COLUMN_MISMATCH':
                return `Timestamp column must be "${issue.expected}" but is "${issue.actual}".`;
            case 'COLUMN_NAME_MISMATCH':
                return `Column "${issue.actual || issue.columnName}" is not part of the existing measurement schema.`;
            case 'COLUMN_TYPE_MISMATCH':
                return `Column "${issue.columnName}" must use type "${this.formatSchemaValue(issue.expected)}" instead of "${this.formatSchemaValue(issue.actual)}".`;
            case 'COLUMN_SCOPE_MISMATCH':
                return `Column "${issue.columnName}" must use role "${this.formatScope(issue.expected)}" instead of "${this.formatScope(issue.actual)}".`;
            default:
                return 'Imported columns must match the existing measurement schema.';
        }
    }

    private formatSchemaValue(value?: string | null): string {
        if (!value) {
            return '-';
        }

        if (value.includes('#')) {
            return value.substring(value.lastIndexOf('#') + 1).toUpperCase();
        }

        return value;
    }

    private formatScope(value?: string | null): string {
        switch (value) {
            case 'HEADER_PROPERTY':
                return 'Header';
            case 'DIMENSION_PROPERTY':
                return 'Dimension';
            case 'MEASUREMENT_PROPERTY':
                return 'Measurement';
            default:
                return value || '-';
        }
    }
}
