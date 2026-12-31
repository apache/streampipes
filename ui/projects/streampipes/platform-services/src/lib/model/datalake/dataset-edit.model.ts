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

/**
 * Identity of one stored event: its timestamp in epoch milliseconds and the
 * values of its dimension properties. A dimension the event does not carry is
 * null.
 */
export interface DatasetRowKey {
    timestamp: number;
    dimensions: Record<string, string | null>;
}

/** New values for some measurement properties of one stored event. */
export interface DatasetRowUpdate {
    key: DatasetRowKey;
    values: Record<string, string | number | boolean>;
}

export interface DatasetEditCapabilities {
    supported: boolean;
    maxRowsPerRequest: number;
    /**
     * Properties that the storage holds in another role than the schema says.
     * If there are any, a change can affect more events than the ones it
     * names and is only made with ignoreStorageMismatch.
     */
    storageMismatches?: string[];
}

export interface DatasetChangedRows {
    changedRows: number;
    storageMismatchIgnored?: boolean;
}

export interface DatasetReplaceRequest {
    column: string;
    search: string;
    replacement: string;
    wholeValue: boolean;
    caseSensitive: boolean;
    startDate?: number;
    endDate?: number;
}

/**
 * One example of a replacement. For a measurement column it describes a
 * single event (timestamp set); for a dimension column it describes a
 * dimension value and the number of events that have it (count set).
 */
export interface DatasetReplaceSample {
    timestamp?: number;
    before: string;
    after: string;
    count?: number;
}

export interface DatasetReplacePreview {
    matches: number;
    dimensionColumn: boolean;
    mergesIntoExistingValues: boolean;
    samples: DatasetReplaceSample[];
}
