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

import '@angular/compiler';
import { HttpErrorResponse } from '@angular/common/http';
import { DatasetMetadata } from '@streampipes/platform-services';
import { ObjectManageDialogResourceConfig } from '@streampipes/shared-ui';
import { of, Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import {
    DatasetOverviewComponent,
    toSaveErrorMessage,
} from './dataset-overview.component';
import { DatasetOverviewEntry } from './dataset-overview-entry';

interface ManageDialogData {
    resource: DatasetMetadata;
    saveMode: string;
    resourceConfig: ObjectManageDialogResourceConfig<DatasetMetadata>;
}

describe('DatasetOverviewComponent', () => {
    function setup() {
        const component = Object.create(
            DatasetOverviewComponent.prototype,
        ) as DatasetOverviewComponent;
        const dataset = {
            elementId: 'dataset-id',
            measureName: 'Machine data',
            storageName: 'machine_data',
            description: 'Hall 3',
        } as DatasetMetadata;
        const updateMeasurement = vi.fn(() => of(undefined as void));
        const afterClosed = new Subject<boolean | undefined>();
        const open = vi.fn(
            (_component: unknown, _config: { data: ManageDialogData }) => ({
                afterClosed: () => afterClosed,
            }),
        );
        const loadAvailableDatasets = vi.fn();
        Object.assign(component, {
            datasetRestService: {
                getMeasurement: () => of(dataset),
                updateMeasurement,
            },
            dialogService: { open },
            translateService: { instant: (key: string) => key },
            loadAvailableDatasets,
        });
        const entry = Object.assign(new DatasetOverviewEntry(), {
            elementId: 'dataset-id',
            name: 'Machine data',
        });
        component.showManageDialog(entry);
        const data = open.mock.calls[0][1].data;
        return {
            data,
            resourceConfig: data.resourceConfig,
            dataset,
            updateMeasurement,
            afterClosed,
            loadAvailableDatasets,
        };
    }

    it('opens the manage dialog with an editable name and description', () => {
        const { data, resourceConfig, dataset } = setup();

        expect(data.saveMode).toBe('immediate');
        expect(data.resource).toEqual(dataset);
        expect(data.resource).not.toBe(dataset);
        expect(resourceConfig.nameProperty).toBe('measureName');
        expect(resourceConfig.resourceNameReadonly).toBeFalsy();
        expect(resourceConfig.showResourceDescription).not.toBe(false);
        expect(resourceConfig.descriptionProperty ?? 'description').toBe(
            'description',
        );
    });

    it('saves the dataset through the update request', () => {
        const { resourceConfig, data, updateMeasurement } = setup();
        data.resource.measureName = 'Renamed';

        resourceConfig.saveResource?.(data.resource);

        expect(updateMeasurement).toHaveBeenCalledWith(
            expect.objectContaining({
                elementId: 'dataset-id',
                measureName: 'Renamed',
            }),
        );
    });

    it('reloads the datasets only after a save', () => {
        const { afterClosed, loadAvailableDatasets } = setup();

        afterClosed.next(undefined);
        expect(loadAvailableDatasets).not.toHaveBeenCalled();

        afterClosed.next(true);
        expect(loadAvailableDatasets).toHaveBeenCalled();
    });

    it('shows the validation message of the backend', () => {
        const { resourceConfig } = setup();
        const message = "A dataset with the name 'Other' already exists.";

        expect(
            resourceConfig.saveErrorMessage?.(
                new HttpErrorResponse({ status: 400, error: message }),
            ),
        ).toBe(message);
    });

    it('shows no message when the error carries none', () => {
        expect(
            toSaveErrorMessage(
                new HttpErrorResponse({ status: 500, error: { code: 1 } }),
            ),
        ).toBeUndefined();
        expect(toSaveErrorMessage(new Error('x'))).toBeUndefined();
    });
});
