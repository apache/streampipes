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

import { describe, expect, it } from 'vitest';
import {
    DataSinkInvocation,
    MappingPropertyUnary,
    OneOfStaticProperty,
} from '@streampipes/platform-services';
import {
    datasetNameProperty,
    setAdapterDatasetDefaults,
} from './adapter-dataset-sink';

describe('Adapter Data Lake sink', () => {
    it('prefills a new dataset from the adapter name and timestamp and uses the edited name for asset linking', () => {
        const sink = DataSinkInvocation.fromData(
            {
                appId: 'org.apache.streampipes.sinks.internal.jvm.dataset',
                staticProperties: [
                    {
                        '@class':
                            'org.apache.streampipes.model.staticproperty.FreeTextStaticProperty',
                        'internalName': 'db_measurement',
                    },
                    {
                        '@class':
                            'org.apache.streampipes.model.staticproperty.MappingPropertyUnary',
                        'internalName': 'timestamp_mapping',
                        'mapsFromOptions': ['s0::measuredAt', 's0::receivedAt'],
                    },
                    {
                        '@class':
                            'org.apache.streampipes.model.staticproperty.OneOfStaticProperty',
                        'internalName': 'schema_update',
                        'options': [
                            { name: 'Update schema' },
                            { name: 'Extend existing schema' },
                        ],
                    },
                ],
            } as unknown as DataSinkInvocation,
            new DataSinkInvocation(),
        );

        setAdapterDatasetDefaults(sink, 'Press 1');
        expect(datasetNameProperty(sink).value).toBe('Press 1');
        expect(
            (sink.staticProperties[1] as MappingPropertyUnary).selectedProperty,
        ).toBe('s0::measuredAt');
        expect(
            (sink.staticProperties[2] as OneOfStaticProperty).options.map(
                o => o.selected,
            ),
        ).toEqual([true, false]);
        datasetNameProperty(sink).value = 'Pressure history';
        expect(datasetNameProperty(sink).value).toBe('Pressure history');
        sink.appId = 'influxdb';
        setAdapterDatasetDefaults(sink, 'Press 2');
        expect(datasetNameProperty(sink)).toBeUndefined();
        expect(sink.staticProperties[0]).toHaveProperty(
            'value',
            'Pressure history',
        );
    });
});
