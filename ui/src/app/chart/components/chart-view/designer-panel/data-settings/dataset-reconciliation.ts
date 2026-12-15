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
    isCompleteFilter,
    EventPropertyUnion,
    FilterExpressionGroup,
    QueryConfig,
} from '@streampipes/platform-services';
import { ChartFieldProviderService } from '../../../../../chart-shared/services/chart-field-provider.service';

export interface DatasetChanges {
    removedFields: string[];
    changedFields: string[];
    removedGroups: string[];
    removedFilters: string[];
    advancedRemoved: boolean;
}

export function hasDatasetChanges(change: DatasetChanges): boolean {
    return !!(
        change.removedFields.length ||
        change.changedFields.length ||
        change.removedGroups.length ||
        change.removedFilters.length
    );
}

// Build a separate query so undo can restore even a nested filter expression intact.
export function reconcileDataset(
    previous: DatasetMetadata | undefined,
    next: DatasetMetadata,
    original: QueryConfig,
    fieldProvider: ChartFieldProviderService,
    automaticFields: boolean,
): { query: QueryConfig; changes?: DatasetChanges } {
    const properties = (measure: DatasetMetadata) =>
        new Map(
            measure.eventSchema.eventProperties.map(
                property => [property.runtimeName, property] as const,
            ),
        );
    const before = previous && properties(previous);
    const after = properties(next);
    const savedFields = before
        ? undefined
        : new Map(
              original.fields?.map(
                  field => [field.runtimeName, field] as const,
              ),
          );
    const type = (p: EventPropertyUnion) =>
        'runtimeType' in p ? p.runtimeType : p['@class'];
    const compatible = (name: string): boolean => {
        const current = after.get(name);
        // A saved chart can be switched before its original schema has loaded.
        if (!before) {
            const numeric = savedFields.get(name)?.numeric;
            return (
                !!current &&
                (numeric === undefined ||
                    numeric === fieldProvider.isNumber(current))
            );
        }
        const old = before.get(name);
        return (
            !!old &&
            !!current &&
            old.propertyScope === current.propertyScope &&
            (type(old) === type(current) ||
                (fieldProvider.isNumber(old) &&
                    fieldProvider.isNumber(current)))
        );
    };

    const query = structuredClone(original);
    const removedFields: string[] = [];
    const changedFields: string[] = [];
    const removedGroups: string[] = [];
    const removedFilters = new Set<string>();
    query.fields = (query.fields ?? []).filter(field => {
        const name = field.runtimeName;
        const keep = compatible(name);
        if (field.selected && !automaticFields) {
            if (!keep) {
                removedFields.push(name);
            } else if (
                before &&
                before.get(name).semanticType !== after.get(name).semanticType
            ) {
                changedFields.push(name);
            }
        }
        return keep;
    });
    query.groupBy = (query.groupBy ?? []).filter(field => {
        if (
            compatible(field.runtimeName) &&
            fieldProvider.isDimensionProperty(after.get(field.runtimeName))
        ) {
            return true;
        }
        if (field.selected) removedGroups.push(field.runtimeName);
        return false;
    });
    query.selectedFilters = (query.selectedFilters ?? []).filter(filter => {
        const name = filter.field?.runtimeName;
        if (!name) return true;
        if (compatible(name)) {
            filter.field = { ...filter.field, measure: next.measureName };
            return true;
        }
        if (isCompleteFilter(filter)) removedFilters.add(name);
        return false;
    });

    // Pruning individual conditions can change the meaning of AND/OR groups.
    const checkExpression = (group: FilterExpressionGroup): boolean => {
        let valid = true;
        for (const child of group.children) {
            if (child.type === 'group') {
                if (!checkExpression(child)) valid = false;
            } else if (!compatible(child.field)) {
                removedFilters.add(child.field);
                valid = false;
            }
        }
        return valid;
    };
    const advancedRemoved =
        !!query.filterExpression && !checkExpression(query.filterExpression);
    if (advancedRemoved) delete query.filterExpression;
    const changes = {
        removedFields,
        changedFields,
        removedGroups,
        removedFilters: [...removedFilters],
        advancedRemoved,
    };
    return { query, changes: hasDatasetChanges(changes) ? changes : undefined };
}
