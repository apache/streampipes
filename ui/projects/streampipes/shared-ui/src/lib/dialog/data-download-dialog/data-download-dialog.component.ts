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
    Input,
    OnInit,
    ViewChild,
    inject,
    ChangeDetectionStrategy,
} from '@angular/core';
import { MatStep, MatStepLabel, MatStepper } from '@angular/material/stepper';
import { DialogRef } from '../base-dialog/dialog-ref';
import { ExportConfig } from './model/export-config.model';
import {
    DataDownloadDataset,
    DataDownloadDialogModel,
} from './model/data-download-dialog.model';
import { DataExportService } from './services/data-export.service';
import { SelectDataComponent } from './components/select-data/select-data.component';
import { SelectFormatComponent } from './components/select-format/select-format.component';
import { DownloadComponent } from './components/download/download.component';
import { MatDivider } from '@angular/material/divider';
import { MatButton } from '@angular/material/button';
import { TranslatePipe } from '@ngx-translate/core';
import { SplitSectionComponent } from '../../components/split-section/split-section.component';
import { SpLabelComponent } from '../../components/sp-label/sp-label.component';
import { getSourceConfigDatasetIdentifier } from '@streampipes/platform-services';

@Component({
    selector: 'sp-data-download-dialog',
    templateUrl: 'data-download-dialog.component.html',
    styleUrls: ['./data-download-dialog.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    providers: [DataExportService],
    imports: [
        MatStepper,
        MatStep,
        SelectDataComponent,
        MatStepLabel,
        SelectFormatComponent,
        DownloadComponent,
        MatDivider,
        MatButton,
        TranslatePipe,
        SplitSectionComponent,
        SpLabelComponent,
    ],
})
export class DataDownloadDialogComponent implements OnInit {
    dialogRef = inject<DialogRef<DataDownloadDialogComponent>>(DialogRef);
    dataExportService = inject(DataExportService);

    @Input() dataDownloadDialogModel: DataDownloadDialogModel;

    @ViewChild('downloadDialogStepper', { static: true })
    downloadDialogStepper: MatStepper;

    @Input()
    exportConfig: ExportConfig;

    datasets: DataDownloadDataset[] = [];

    ngOnInit() {
        this.datasets = this.resolveDatasets();
        const dataset = this.datasets[0];

        this.exportConfig ??= {
            dataExportConfig: {
                dataRangeConfiguration: 'all',
                missingValueBehaviour: 'ignore',
                measurement: dataset?.identifier,
                measurementName: dataset?.name,
            },
            formatExportConfig: {
                format: 'csv',
                delimiter: 'comma',
                headerColumnName: 'key',
            },
        };
    }

    get multipleMeasurements(): boolean {
        return this.datasets.length > 1;
    }

    exitDialog() {
        this.dialogRef.close();
    }

    nextStep() {
        this.downloadDialogStepper.next();
    }

    previousStep() {
        this.downloadDialogStepper.previous();
    }

    downloadData() {
        if (
            this.exportConfig.dataExportConfig.dataRangeConfiguration ===
            'visible'
        ) {
            this.exportConfig.dataExportConfig.dateRange =
                this.dataDownloadDialogModel.dataExplorerDateRange;
        }

        this.dataExportService.downloadMeasurements(
            this.exportConfig,
            this.dataDownloadDialogModel,
            this.datasets,
        );
        this.downloadDialogStepper.next();
    }

    private resolveDatasets(): DataDownloadDataset[] {
        const model = this.dataDownloadDialogModel;
        if (model.datasets?.length) {
            return model.datasets.filter(
                (dataset, index, all) =>
                    all.findIndex(d => d.identifier === dataset.identifier) ===
                    index,
            );
        }
        if (model.measureNames?.length) {
            return [...new Set(model.measureNames)].map(name =>
                this.byName(name),
            );
        }
        if (model.measureName !== undefined) {
            return [this.byName(model.measureName)];
        }
        const sourceConfig = model.dataExplorerDataConfig.sourceConfigs[0];
        return [
            {
                identifier: getSourceConfigDatasetIdentifier(sourceConfig),
                name: sourceConfig.measureName,
            },
        ];
    }

    private byName(name: string): DataDownloadDataset {
        return { identifier: name, name };
    }
}
