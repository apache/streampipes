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

import { inject, Injectable } from '@angular/core';
import {
    HttpClient,
    HttpContext,
    HttpParams,
    HttpRequest,
    HttpHeaders,
} from '@angular/common/http';
import { Observable, of } from 'rxjs';
import { DatasetMetadata, SpQueryResult } from '../model/gen/streampipes-model';
import { map } from 'rxjs/operators';
import { DatalakeQueryParameters } from '../model/datalake/DatalakeQueryParameters';
import {
    DatasetChangedRows,
    DatasetEditCapabilities,
    DatasetReplacePreview,
    DatasetReplaceRequest,
    DatasetRowKey,
    DatasetRowUpdate,
} from '../model/datalake/dataset-edit.model';
import { NGX_LOADING_BAR_IGNORED } from '@ngx-loading-bar/http-client';
import {
    DatasetSummaryDto,
    ResourceSummaryDto,
} from '../model/resource/resource-summary.model';
import {
    CsvImportJobStartResult,
    CsvImportJobStatus,
    CsvImportPreviewRequest,
    CsvImportPreviewResult,
    CsvImportRequest,
    CsvImportSchemaValidationRequest,
    CsvImportSchemaValidationResult,
} from '../model/datalake/csv-import.model';

@Injectable({
    providedIn: 'root',
})
export class DatalakeRestService {
    private http = inject(HttpClient);

    private get baseUrl() {
        return '/streampipes-backend';
    }

    public get dataLakeUrl() {
        return this.baseUrl + '/api/v4' + '/datalake';
    }

    public get dataLakeMeasureUrl() {
        return this.baseUrl + '/api/v4/datalake/measure';
    }

    public get dataLakeImportUrl() {
        return this.baseUrl + '/api/v4/datalake/import';
    }

    getMeasurementEntryCount(
        measurementId: string,
        daysBack = -1,
    ): Observable<number> {
        return this.http.get<number>(
            `${this.dataLakeMeasureUrl}/${encodeURIComponent(measurementId)}/count`,
            {
                params: {
                    daysBack,
                },
            },
        );
    }

    getAllMeasurementSeries(): Observable<DatasetMetadata[]> {
        const url = this.dataLakeUrl + '/measurements';
        return this.http.get(url).pipe(
            map(response => {
                return (response as any[]).map(p =>
                    DatasetMetadata.fromData(p),
                );
            }),
        );
    }

    getMeasurementSummary(): Observable<ResourceSummaryDto<DatasetSummaryDto>> {
        return this.http.get<ResourceSummaryDto<DatasetSummaryDto>>(
            `${this.dataLakeMeasureUrl}/summary`,
        );
    }

    getMeasurement(id: string): Observable<DatasetMetadata> {
        return this.http
            .get(`${this.dataLakeMeasureUrl}/${id}`)
            .pipe(map(res => res as DatasetMetadata));
    }

    /**
     * Updates the dataset metadata. A changed measureName renames the dataset;
     * the storage name is assigned by the server and cannot be changed.
     */
    updateMeasurement(dataset: DatasetMetadata): Observable<void> {
        return this.http.put<void>(
            `${this.dataLakeMeasureUrl}/${encodeURIComponent(dataset.elementId)}`,
            dataset,
        );
    }

    getMeasurementByName(name: string): Observable<DatasetMetadata> {
        return this.http
            .get(
                `${this.dataLakeMeasureUrl}/byName/${encodeURIComponent(name)}`,
            )
            .pipe(map(res => res as DatasetMetadata));
    }

    performMultiQuery(
        queryParams: DatalakeQueryParameters[],
    ): Observable<SpQueryResult[]> {
        return this.http
            .post(`${this.dataLakeUrl}/query`, queryParams, {
                headers: { ignoreLoadingBar: '' },
            })
            .pipe(map(response => response as SpQueryResult[]));
    }

    getLatestMeasurementEvents(
        measurementNames: string[],
    ): Observable<Record<string, number>> {
        return this.http.post<Record<string, number>>(
            `${this.dataLakeUrl}/measurements/latest-events`,
            measurementNames,
            {
                context: new HttpContext().set(NGX_LOADING_BAR_IGNORED, true),
            },
        );
    }

    getData(
        index: string,
        queryParams: DatalakeQueryParameters,
        ignoreLoadingBar = false,
    ): Observable<SpQueryResult> {
        const columns = queryParams.columns;
        const context = ignoreLoadingBar
            ? new HttpContext().set(NGX_LOADING_BAR_IGNORED, true)
            : undefined;
        if (columns === '') {
            const emptyQueryResult = new SpQueryResult();
            emptyQueryResult.total = 0;
            return of(emptyQueryResult);
        } else {
            const url =
                this.dataLakeUrl + '/measurements/' + encodeURIComponent(index);
            return this.http.get<SpQueryResult>(url, {
                params: queryParams as unknown as HttpParams,
                context,
            });
        }
    }

    getTagValues(
        index: string,
        fieldNames: string[],
    ): Observable<Map<string, string[]>> {
        if (!fieldNames.length) return of(new Map<string, string[]>());
        return this.http
            .get<Record<string, string[]>>(
                `${this.dataLakeUrl}/measurements/${encodeURIComponent(index)}/tags`,
                { params: { fields: fieldNames.join(',') } },
            )
            .pipe(map(response => new Map(Object.entries(response))));
    }

    downloadRawData(
        index: string,
        formatConfig: Record<string, any>,
        missingValueBehaviour: string,
        startTime?: number,
        endTime?: number,
    ) {
        const queryParams =
            startTime && endTime
                ? { ...formatConfig, startDate: startTime, endDate: endTime }
                : {
                      ...formatConfig,
                      missingValueBehaviour,
                  };

        return this.buildDownloadRequest(index, queryParams);
    }

    downloadQueriedData(
        index: string,
        formatConfig: Record<string, any>,
        missingValueBehaviour: string,
        queryParams: DatalakeQueryParameters,
    ) {
        const qp = { ...formatConfig, ...queryParams, missingValueBehaviour };

        return this.buildDownloadRequest(index, qp);
    }

    cleanup(index: string, config: any) {
        const url = `${this.dataLakeUrl}/${encodeURIComponent(index)}/cleanup`;
        const request = new HttpRequest('POST', url, config, {
            headers: new HttpHeaders({ 'Content-Type': 'application/json' }), // optional if already handled globally
        });

        return this.http.request(request);
    }

    deleteData(
        measurementName: string,
        startTime: number,
        endTime: number,
    ): Observable<void> {
        const params = new HttpParams()
            .set('startDate', startTime.toString())
            .set('endDate', endTime.toString());
        return this.http.delete<void>(
            `${this.dataLakeUrl}/measurements/${encodeURIComponent(measurementName)}`,
            { params },
        );
    }

    deleteCleanup(index: string) {
        const url = `${this.dataLakeUrl}/${encodeURIComponent(index)}/cleanup`;
        return this.http.delete(url);
    }

    runCleanupNow(index: string) {
        const url = `${this.dataLakeUrl}/${encodeURIComponent(index)}/runSyncNow`;
        const request = new HttpRequest('POST', url, {});

        return this.http.request(request);
    }

    buildDownloadRequest(index: string, queryParams: any) {
        const url =
            this.dataLakeUrl +
            '/measurements/' +
            encodeURIComponent(index) +
            '/download';
        const request = new HttpRequest('GET', url, {
            reportProgress: true,
            responseType: 'blob',
            params: this.toHttpParams(queryParams),
        });

        return this.http.request(request);
    }

    store(
        measureName: string,
        spQueryResult: SpQueryResult,
        ignoreSchemaMismatch = false,
    ): Observable<void> {
        return this.http.post<void>(
            `${this.dataLakeUrl}/measurements/${encodeURIComponent(measureName)}`,
            spQueryResult,
            { params: { ignoreSchemaMismatch } },
        );
    }

    getDatasetEditCapabilities(
        datasetId: string,
    ): Observable<DatasetEditCapabilities> {
        return this.http.get<DatasetEditCapabilities>(
            `${this.datasetRowsUrl(datasetId)}/capabilities`,
        );
    }

    /**
     * Overwrites measurement values of single stored events. Values that
     * are not listed keep their stored value.
     *
     * @param ignoreStorageMismatch change the data although the stored events
     * do not match the schema (see DatasetEditCapabilities.storageMismatches)
     */
    updateDatasetRows(
        datasetId: string,
        updates: DatasetRowUpdate[],
        ignoreStorageMismatch = false,
    ): Observable<DatasetChangedRows> {
        return this.http.put<DatasetChangedRows>(
            this.datasetRowsUrl(datasetId),
            { updates },
            { params: this.mismatchParams(ignoreStorageMismatch) },
        );
    }

    deleteDatasetRows(
        datasetId: string,
        keys: DatasetRowKey[],
        ignoreStorageMismatch = false,
    ): Observable<DatasetChangedRows> {
        return this.http.post<DatasetChangedRows>(
            `${this.datasetRowsUrl(datasetId)}/delete`,
            { keys },
            { params: this.mismatchParams(ignoreStorageMismatch) },
        );
    }

    previewDatasetReplace(
        datasetId: string,
        request: DatasetReplaceRequest,
    ): Observable<DatasetReplacePreview> {
        return this.http.post<DatasetReplacePreview>(
            `${this.datasetRowsUrl(datasetId)}/replace/preview`,
            request,
        );
    }

    replaceDatasetValues(
        datasetId: string,
        request: DatasetReplaceRequest,
        ignoreStorageMismatch = false,
    ): Observable<DatasetChangedRows> {
        return this.http.post<DatasetChangedRows>(
            `${this.datasetRowsUrl(datasetId)}/replace`,
            request,
            { params: this.mismatchParams(ignoreStorageMismatch) },
        );
    }

    private mismatchParams(ignoreStorageMismatch: boolean): HttpParams {
        return ignoreStorageMismatch
            ? new HttpParams().set('ignoreStorageMismatch', 'true')
            : new HttpParams();
    }

    private datasetRowsUrl(datasetId: string): string {
        return `${this.dataLakeUrl}/measurements/${encodeURIComponent(datasetId)}/rows`;
    }

    toHttpParams(queryParamObject: any): HttpParams {
        return new HttpParams({ fromObject: queryParamObject });
    }

    removeData(index: string) {
        const url =
            this.dataLakeUrl + '/measurements/' + encodeURIComponent(index);

        return this.http.delete(url);
    }

    previewImport(
        request: CsvImportPreviewRequest,
        file?: File,
    ): Observable<CsvImportPreviewResult> {
        if (file) {
            const formData = new FormData();
            formData.append('file', file, file.name);
            formData.append(
                'request',
                new Blob([JSON.stringify(request)], {
                    type: 'application/json',
                }),
            );

            return this.http.post<CsvImportPreviewResult>(
                `${this.dataLakeImportUrl}/preview`,
                formData,
            );
        }

        return this.http.post<CsvImportPreviewResult>(
            `${this.dataLakeImportUrl}/preview`,
            request,
        );
    }

    validateImportSchema(
        request: CsvImportSchemaValidationRequest,
    ): Observable<CsvImportSchemaValidationResult> {
        return this.http.post<CsvImportSchemaValidationResult>(
            `${this.dataLakeImportUrl}/validate-schema`,
            request,
        );
    }

    importCsvData(
        request: CsvImportRequest,
    ): Observable<CsvImportJobStartResult> {
        return this.http.post<CsvImportJobStartResult>(
            this.dataLakeImportUrl,
            request,
        );
    }

    getCsvImportJobStatus(jobId: string): Observable<CsvImportJobStatus> {
        return this.http.get<CsvImportJobStatus>(
            `${this.dataLakeImportUrl}/${encodeURIComponent(jobId)}`,
        );
    }

    dropSingleMeasurementSeries(index: string) {
        const url =
            this.dataLakeUrl +
            '/measurements/' +
            encodeURIComponent(index) +
            '/drop';
        return this.http.delete(url);
    }

    dropAllMeasurementSeries() {
        const url = this.dataLakeUrl + '/measurements/';
        return this.http.delete(url);
    }

    private getQueryParameters(
        columns?: string,
        startDate?: number,
        endDate?: number,
        page?: number,
        limit?: number,
        offset?: number,
        groupBy?: string,
        order?: string,
        aggregationFunction?: string,
        timeInterval?: string,
    ): DatalakeQueryParameters {
        const queryParams: DatalakeQueryParameters = {};

        if (columns) {
            queryParams.columns = columns;
        }

        if (startDate) {
            queryParams.startDate = startDate;
        }

        if (endDate) {
            queryParams.endDate = endDate;
        }

        if (page) {
            queryParams.page = page;
        }

        if (limit) {
            queryParams.limit = limit;
        }

        if (offset) {
            queryParams.offset = offset;
        }

        if (groupBy) {
            queryParams.groupBy = groupBy;
        }

        if (order) {
            queryParams.order = order;
        }

        if (aggregationFunction) {
            queryParams.aggregationFunction = aggregationFunction;
        }

        if (timeInterval) {
            queryParams.timeInterval = timeInterval;
        }

        return queryParams;
    }
}
