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
    DataSinkInvocation,
    FreeTextStaticProperty,
    MappingPropertyUnary,
    OneOfStaticProperty,
} from '@streampipes/platform-services';

const DATASET_SINK_ID = 'org.apache.streampipes.sinks.internal.jvm.dataset';

export function datasetNameProperty(
    sink: DataSinkInvocation,
): FreeTextStaticProperty | undefined {
    if (sink.appId !== DATASET_SINK_ID) return undefined;
    return sink.staticProperties.find(
        (prop): prop is FreeTextStaticProperty =>
            prop.internalName === 'db_measurement' && 'value' in prop,
    );
}

export function setAdapterDatasetDefaults(
    sink: DataSinkInvocation,
    adapterName: string,
): void {
    if (sink.appId !== DATASET_SINK_ID) return;
    const name = datasetNameProperty(sink);
    if (name) name.value = adapterName;
    for (const prop of sink.staticProperties) {
        if (
            prop instanceof MappingPropertyUnary &&
            prop.internalName === 'timestamp_mapping'
        ) {
            prop.selectedProperty = prop.mapsFromOptions[0];
        } else if (
            prop instanceof OneOfStaticProperty &&
            prop.internalName === 'schema_update'
        ) {
            prop.options.forEach(
                option => (option.selected = option.name === 'Update schema'),
            );
        }
    }
}
