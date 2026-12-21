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
    DatasetMetadata,
    DataType,
    FieldConfig,
} from '@streampipes/platform-services';

export function chartDataset(
    measureName: string,
    dimensions: string[],
    measurements: string[] = [],
): DatasetMetadata {
    const property = (runtimeName: string, dimension: boolean) => ({
        '@class': 'org.apache.streampipes.model.schema.EventPropertyPrimitive',
        runtimeName,
        'runtimeType': dimension ? DataType.STRING : DataType.DOUBLE,
        'propertyScope': dimension
            ? 'DIMENSION_PROPERTY'
            : 'MEASUREMENT_PROPERTY',
        'semanticType': 'original',
    });
    return {
        measureName,
        elementId: 'id-' + measureName,
        eventSchema: {
            eventProperties: [
                ...dimensions.map(name => property(name, true)),
                ...measurements.map(name => property(name, false)),
            ],
        },
    } as DatasetMetadata;
}

export function selectedDimension(runtimeName: string): FieldConfig {
    return { runtimeName, selected: true, numeric: false };
}
