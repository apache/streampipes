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

import { AssetSelection } from '../asset-browser/asset-context-index';
import { SpLabel } from '@streampipes/platform-services';

export interface SpTableMultiActionOption {
    value: string;
    label: string;
    icon?: string;
    disabled?: boolean;
}

export interface SpTableMultiActionExecuteEvent<T> {
    selectedRows: T[];
    action: string | null;
}

export interface SpTableAssetContextConfig {
    resourceLinkType: string;
    resourceIdKey?: string;
    hideBelowWidth?: number;
}

export interface SpTableNameSearchConfig<T = Record<string, unknown>> {
    enabled: boolean;
    placeholder?: string;
    searchKey?: Array<keyof T>;
}

export class SpTableAssetContextValue {
    id: string;
    label: string;
    tooltip?: string;

    constructor(id: string, label: string, tooltip?: string) {
        this.id = id;
        this.label = label;
        this.tooltip = tooltip;
    }
}

export class SpTableResolvedAssetContext {
    assets: SpTableAssetContextValue[];
    sites: SpTableAssetContextValue[];
    labels: SpLabel[];
    sortValue: string;

    constructor() {
        this.assets = [];
        this.sites = [];
        this.labels = [];
        this.sortValue = '';
    }
}

export type SpTableColumnFilterType =
    'text' | 'enum' | 'assetContext' | 'date' | 'number';

export type SpTableColumnFilterOperator =
    | 'contains'
    | 'notContains'
    | 'startsWith'
    | 'equals'
    | 'empty'
    | 'is'
    | 'anyTime'
    | 'last24h'
    | 'last7d'
    | 'last30d'
    | 'olderThan30d'
    | 'before'
    | 'onOrAfter'
    | 'between'
    | 'atLeast'
    | 'atMost';

/** Value a column filter compares against, read from one row. */
export type SpTableColumnFilterValue =
    string | number | boolean | null | undefined | string[];

export interface SpTableColumnFilterOption {
    value: string;
    /** Label or translation key shown in the value list. */
    label: string;
}

/**
 * Describes a column that can be filtered. The column header passes the same
 * id to an `sp-table-column-filter` button.
 */
export interface SpTableColumnFilterConfig<T = unknown> {
    columnId: string;
    /** Label or translation key of the column. */
    label: string;
    type: SpTableColumnFilterType;
    /**
     * Reads the compared value from a row. Defaults to the sorting data
     * accessor of the data source.
     */
    value?: (row: T) => SpTableColumnFilterValue;
    /** Fixed values of enum columns. Defaults to the values in the data. */
    options?: SpTableColumnFilterOption[];
    /** Turns a value from the data into a readable label. */
    optionLabel?: (value: string) => string;
    /** Offers "Is empty" for text columns whose value can be missing. */
    allowEmpty?: boolean;
    /** A direct asset filter normally reads assetId. Set for document IDs instead. */
    assetElementId?: boolean;
}

export interface SpTableColumnFilter {
    operator: SpTableColumnFilterOperator;
    /** Text, number or ISO date (yyyy-MM-dd), depending on the type. */
    value: string;
    /** Upper bound of the `between` operator. */
    valueTo: string;
    context?: AssetSelection;
    version?: 1;
    /** Selected values of enum filters. */
    values: string[];
}
