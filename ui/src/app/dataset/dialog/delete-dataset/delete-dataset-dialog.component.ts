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
    Component,
    inject,
    Input,
    OnInit,
    ChangeDetectionStrategy,
} from '@angular/core';
import { DialogRef, SpSpinnerComponent } from '@streampipes/shared-ui';
import { DatalakeRestService } from '@streampipes/platform-services';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { MatButton } from '@angular/material/button';
import { catchError, from, map, mergeMap, of, toArray } from 'rxjs';
import { MatDivider } from '@angular/material/divider';

/** A dataset to delete or truncate: requests use the element ID, the name is only displayed. */
export interface DatasetReference {
    elementId: string;
    name: string;
}

@Component({
    selector: 'sp-delete-dataset-dialog',
    templateUrl: './delete-dataset-dialog.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatButton, SpSpinnerComponent, MatDivider, TranslatePipe],
})
export class DeleteDatasetDialogComponent implements OnInit {
    /** Set when the dialog acts on a single dataset. */
    @Input()
    dataset: DatasetReference;

    @Input()
    deleteDialog: boolean;

    @Input()
    datasets: DatasetReference[];

    @Input()
    skippedDatasetNames: string[] = [];

    failedDatasets: DatasetReference[] = [];
    hasChanges = false;
    isInProgress = false;
    currentStatus: any;

    private dialogRef = inject(DialogRef<DeleteDatasetDialogComponent>);
    private datalakeRestService = inject(DatalakeRestService);
    private translateService = inject(TranslateService);

    confirmDeleteMessage = '';
    confirmTruncateMessage = '';

    ngOnInit() {
        this.datasets ??= [this.dataset];
        this.confirmDeleteMessage = this.translateService.instant(
            this.dataset
                ? 'Do you really want to delete the dataset {{index}}?'
                : 'Delete the selected datasets?',
            { index: this.dataset?.name },
        );
        this.confirmTruncateMessage = this.translateService.instant(
            this.dataset
                ? 'Do you really want to truncate the data in {{index}}?'
                : 'Truncate all data in the selected datasets?',
            { index: this.dataset?.name },
        );
    }

    close(refreshDataLakeIndex: boolean) {
        this.dialogRef.close(refreshDataLakeIndex || this.hasChanges);
    }

    truncateData() {
        this.execute(false);
    }

    deleteData() {
        this.execute(true);
    }

    private execute(deleteDatasets: boolean): void {
        if (this.isInProgress || !this.datasets.length) {
            return;
        }
        this.isInProgress = true;
        this.failedDatasets = [];
        this.currentStatus = this.translateService.instant(
            deleteDatasets ? 'Deleting data...' : 'Truncating data...',
        );
        from(this.datasets)
            .pipe(
                mergeMap(
                    dataset =>
                        (deleteDatasets
                            ? this.datalakeRestService.dropSingleMeasurementSeries(
                                  dataset.elementId,
                              )
                            : this.datalakeRestService.removeData(
                                  dataset.elementId,
                              )
                        ).pipe(
                            map(() => ({ dataset, success: true })),
                            catchError(() => of({ dataset, success: false })),
                        ),
                    4,
                ),
                toArray(),
            )
            .subscribe(results => {
                this.isInProgress = false;
                this.hasChanges ||= results.some(result => result.success);
                this.failedDatasets = results
                    .filter(result => !result.success)
                    .map(result => result.dataset);
                if (!this.failedDatasets.length) {
                    this.close(true);
                } else {
                    this.datasets = [...this.failedDatasets];
                }
            });
    }
}
