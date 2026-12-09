/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */
import {
    DataExplorerDataConfig,
    DateRange,
} from '@streampipes/platform-services';

/**
 * A dataset to download: the identifier (element ID or name) is sent to the
 * server, the name is shown and used for the file name.
 */
export interface DataDownloadDataset {
    identifier: string;
    name: string;
}

/**
 * Provide either datasets (preferred), measureName without additional configuration,
 * measureNames to download several measurements with shared export settings,
 * or dataConfig to allow selection of multiple sources
 */
export interface DataDownloadDialogModel {
    // option 0 provide one or several datasets; each is downloaded as a
    // separate file using the same export configuration
    datasets?: DataDownloadDataset[];

    // option 1 provide a measurement name
    measureName?: string;

    // option 1b provide several measurement names; each is downloaded as a
    // separate file using the same export configuration
    measureNames?: string[];

    // option 2 provide data explorer configs
    dataExplorerDateRange?: DateRange;
    dataExplorerDataConfig?: DataExplorerDataConfig;
}
