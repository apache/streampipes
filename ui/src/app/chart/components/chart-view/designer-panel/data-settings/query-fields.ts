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

import { FieldConfig, SourceConfig } from '@streampipes/platform-services';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';

const INITIAL_FIELD_COUNT = 3;

// Build both lists before rendering so the preview and the editor see the same query.
export function buildQueryFields(
    source: SourceConfig,
    provider: ChartFieldProviderService,
    automatic: boolean,
): { fields: FieldConfig[]; groupBy: FieldConfig[] } {
    const previous = source.queryConfig.fields ?? [];
    const groupBy = source.queryConfig.groupBy ?? [];
    const saved = new Map(previous.map(f => [f.runtimeName, f]));
    const groups = new Map(groupBy.map(field => [field.runtimeName, field]));
    const fields: FieldConfig[] = [];
    const dimensions = new Map<string, FieldConfig>();

    const properties = [...source.measure.eventSchema.eventProperties].sort(
        (a, b) => a.runtimeName.localeCompare(b.runtimeName),
    );
    for (const property of properties) {
        const { runtimeName } = property;
        const numeric = provider.isNumber(property);
        if (provider.isDimensionProperty(property)) {
            dimensions.set(runtimeName, {
                runtimeName,
                numeric,
                selected: groups.get(runtimeName)?.selected ?? false,
            });
            // InfluxDB cannot aggregate dimension columns.
            if (source.queryType !== 'raw') continue;
        }
        const field = saved.get(runtimeName);
        fields.push({
            ...field,
            runtimeName,
            numeric,
            selected: field?.selected ?? false,
            aggregations: field?.aggregations ?? [numeric ? 'MEAN' : 'MODE'],
        });
    }
    if (automatic && !fields.some(field => field.selected)) {
        for (const field of fields.slice(0, INITIAL_FIELD_COUNT)) {
            field.selected = true;
        }
    }
    // Keep saved grouping order, appending new dimensions alphabetically.
    const names = new Set([...groups.keys(), ...dimensions.keys()]);
    return {
        fields,
        groupBy: Array.from(names)
            .filter(name => dimensions.has(name))
            .map(name => dimensions.get(name)),
    };
}
