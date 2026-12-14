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

import { DatasetMetadata } from '../gen/streampipes-model';

export interface DataExplorerFieldCharacteristics {
    dimension: boolean;
    numeric: boolean;
    binary: boolean;
    /** Integer or long runtime type; absent in configurations saved by older releases. */
    integer?: boolean;
    semanticTypes: string[];
}

export interface DataExplorerField {
    runtimeName: string;
    aggregation?: string;
    measurementUnitResourceId?: string;
    measure: string;
    fullDbName: string;
    sourceIndex: number;
    fieldCharacteristics: DataExplorerFieldCharacteristics;
}

export interface FieldConfig {
    runtimeName: string;
    aggregations?: string[];
    alias?: string;
    selected: boolean;
    numeric: boolean;
}

export interface SelectedFilter {
    field?: DataExplorerField;
    operator: string;
    value: any;
    chainingOperator?: LogicalOperator;
}

export type LogicalOperator = 'AND' | 'OR';

export interface FilterExpressionCondition {
    type: 'condition';
    field: string;
    operator: string;
    condition: any;
}

export interface FilterExpressionGroup {
    type: 'group';
    operator: LogicalOperator;
    children: Array<FilterExpressionCondition | FilterExpressionGroup>;
}

export interface QueryConfig {
    selectedFilters: SelectedFilter[];
    filterExpression?: FilterExpressionGroup;
    fields?: FieldConfig[];
    resultLabelOverrides?: Record<string, string>;
    groupBy?: FieldConfig[];
    limit?: number;
    page?: number;
    order?: 'ASC' | 'DESC';
    autoAggregate?: boolean;
    aggregationValue?: number;
    aggregationTimeUnit?: string;
    aggregationFunction?: string;
    fill?: string | number;
}

export interface SourceConfig {
    /**
     * Element ID of the dataset; this is the reference to the dataset.
     * Missing in charts stored or exported by older releases.
     */
    datasetId?: string;
    /** Name of the dataset, kept for display only. */
    measureName: string;
    /** Copy of the dataset metadata, kept for display and field selection. */
    measure?: DatasetMetadata;
    queryConfig: QueryConfig;
    queryType: 'raw' | 'aggregated' | 'single';
}

/**
 * Returns the identifier to use for REST calls and comparisons with datasets:
 * the dataset element ID, or the name for source configs that were stored
 * before charts referenced datasets by ID.
 */
export function getSourceConfigDatasetIdentifier(
    sourceConfig: SourceConfig,
): string {
    return sourceConfig.datasetId || sourceConfig.measureName;
}

export interface DataExplorerDataConfig {
    sourceConfigs: SourceConfig[];
    ignoreTooMuchDataWarning: boolean;
    ignoreMissingValues: boolean;
}

export type MissingValueBehaviour = 'ignore' | 'empty';
