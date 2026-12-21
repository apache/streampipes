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

import { Injectable, OnDestroy, inject, signal } from '@angular/core';
import {
    DatalakeRestService,
    getSourceConfigDatasetIdentifier,
    SourceConfig,
} from '@streampipes/platform-services';
import { EMPTY, Subscription, catchError, finalize } from 'rxjs';
import { ChartFieldProviderService } from '../../../../../../chart-shared/services/chart-field-provider.service';

// Scoped to the panel. The advanced dialog receives the same instance as the simple rows.
@Injectable()
export class FilterSuggestions implements OnDestroy {
    private readonly api = inject(DatalakeRestService);
    private readonly fields = inject(ChartFieldProviderService);
    private dataset: string;
    private dimensions = new Set<string>();
    private pending = new Set<string>();
    private requests = new Subscription();
    private readonly values = signal(new Map<string, string[]>());

    reset(source: SourceConfig): void {
        this.requests.unsubscribe();
        this.requests = new Subscription();
        this.dataset = getSourceConfigDatasetIdentifier(source);
        this.dimensions.clear();
        const values = new Map<string, string[]>();
        for (const property of source.measure.eventSchema.eventProperties) {
            if (this.fields.isDimensionProperty(property)) {
                this.dimensions.add(property.runtimeName);
            } else if (this.fields.isBoolean(property)) {
                values.set(property.runtimeName, ['true', 'false']);
            }
        }
        this.values.set(values);
    }

    get(field: string): string[] {
        return this.values().get(field) ?? [];
    }

    load(field: string): void {
        if (
            !this.dimensions.has(field) ||
            this.values().has(field) ||
            this.pending.has(field)
        ) {
            return;
        }
        this.pending.add(field);
        this.requests.add(
            this.api
                .getTagValues(this.dataset, [field])
                .pipe(
                    // A suggestion failure must not block typing or retries on the next focus.
                    catchError(() => EMPTY),
                    finalize(() => this.pending.delete(field)),
                )
                .subscribe(result =>
                    this.values.update(values =>
                        new Map(values).set(field, result.get(field) ?? []),
                    ),
                ),
        );
    }

    ngOnDestroy(): void {
        this.requests.unsubscribe();
    }
}
