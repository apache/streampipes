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

import { StaticPropertyUnion } from '@streampipes/platform-services';

const DATASET_SINK_APP_ID = 'org.apache.streampipes.sinks.internal.jvm.dataset';
const DATASET_SINK_DATASET_ID_KEY = 'dataset_id';

/**
 * Returns true for static properties that core sets and users must not edit, such as the
 * ID of the dataset a dataset sink is bound to. They are neither rendered nor stored in
 * pipeline element templates, but stay in the pipeline element and are saved unchanged.
 */
export function isCoreManagedStaticProperty(
    appId: string,
    staticProperty: StaticPropertyUnion,
): boolean {
    return (
        appId === DATASET_SINK_APP_ID &&
        staticProperty.internalName === DATASET_SINK_DATASET_ID_KEY
    );
}
