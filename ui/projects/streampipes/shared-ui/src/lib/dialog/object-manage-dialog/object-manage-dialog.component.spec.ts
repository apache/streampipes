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
import { UntypedFormControl, UntypedFormGroup } from '@angular/forms';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ObjectManageDialogComponent } from './object-manage-dialog.component';
import {
    OBJECT_MANAGE_RESOURCE_UNCHANGED,
    ObjectManageDialogResource,
    ObjectManageDialogResourceConfig,
} from './model/object-manage-model.model';

describe('ObjectManageDialogComponent', () => {
    function setup(resourceConfig: ObjectManageDialogResourceConfig) {
        const component = Object.create(
            ObjectManageDialogComponent.prototype,
        ) as ObjectManageDialogComponent;
        const close = vi.fn();
        const resource: ObjectManageDialogResource = {
            elementId: 'id',
            name: 'Old name',
        };
        Object.assign(component, {
            createMode: true,
            isAssetAdmin: false,
            saveMode: 'immediate',
            saveFailed: false,
            resource,
            resourceConfig: { nameProperty: 'name', ...resourceConfig },
            parentForm: new UntypedFormGroup({
                resourceName: new UntypedFormControl(' New name '),
                resourceDescription: new UntypedFormControl(''),
            }),
            selectedAssets: [],
            deselectedAssets: [],
            originalAssets: [],
            dialogRef: { close },
        });
        return { component, close, resource };
    }

    it('closes after a successful save', async () => {
        const saveResource = vi.fn(() => Promise.resolve());
        const { component, close, resource } = setup({ saveResource });

        await component.save();

        expect(saveResource).toHaveBeenCalledWith(resource);
        expect(resource.name).toBe('New name');
        expect(component.saveFailed).toBe(false);
        expect(close).toHaveBeenCalledWith(true);
    });

    it('stays open and shows the message of a failed save', async () => {
        const error = new Error('rejected');
        const { component, close } = setup({
            saveResource: () => Promise.reject(error),
            saveErrorMessage: e => (e === error ? 'Name is taken.' : 'other'),
        });

        await component.save();

        expect(component.saveFailed).toBe(true);
        expect(component.saveError).toBe('Name is taken.');
        expect(close).not.toHaveBeenCalled();
    });

    it('clears the error when the next save succeeds', async () => {
        let fail = true;
        const { component, close } = setup({
            saveResource: () =>
                fail ? Promise.reject(new Error()) : Promise.resolve(),
            saveErrorMessage: () => 'failed',
        });

        await component.save();
        fail = false;
        await component.save();

        expect(component.saveFailed).toBe(false);
        expect(component.saveError).toBeUndefined();
        expect(close).toHaveBeenCalledWith(true);
    });

    it('reports a partial save and reloads on cancel when a later step fails', async () => {
        const { component, close } = setup({
            saveResource: () => Promise.resolve(),
            saveErrorMessage: () => 'Permission update failed.',
        });
        Object.assign(component, {
            permissionsService: {
                updatePermission: () => throwError(() => new Error('denied')),
            },
            permission: { objectInstanceId: 'id' },
        });

        await component.save();

        expect(component.saveFailed).toBe(true);
        expect(component.savedPartly).toBe(true);
        expect(close).not.toHaveBeenCalled();

        component.cancel();

        expect(close).toHaveBeenCalledWith(true);
    });

    it('does not report a partial save when the resource was unchanged', async () => {
        const { component, close } = setup({
            saveResource: () =>
                Promise.resolve(OBJECT_MANAGE_RESOURCE_UNCHANGED),
            saveErrorMessage: () => 'Permission update failed.',
        });
        Object.assign(component, {
            permissionsService: {
                updatePermission: () => throwError(() => new Error('denied')),
            },
            permission: { objectInstanceId: 'id' },
        });

        await component.save();

        expect(component.saveFailed).toBe(true);
        expect(component.savedPartly).toBe(false);

        component.cancel();

        expect(close).toHaveBeenCalledWith(undefined);
    });

    it('reports a later failed save as failed, but still reloads on cancel', async () => {
        let rejectResource = false;
        let rejectPermission = true;
        const { component, close } = setup({
            saveResource: () =>
                rejectResource
                    ? Promise.reject(new Error())
                    : Promise.resolve(),
            saveErrorMessage: () => 'failed',
        });
        Object.assign(component, {
            permissionsService: {
                updatePermission: () =>
                    rejectPermission
                        ? throwError(() => new Error('denied'))
                        : of(undefined),
            },
            permission: { objectInstanceId: 'id' },
        });

        await component.save();
        expect(component.savedPartly).toBe(true);

        rejectResource = true;
        rejectPermission = false;
        await component.save();

        expect(component.saveFailed).toBe(true);
        expect(component.savedPartly).toBe(false);

        component.cancel();

        expect(close).toHaveBeenCalledWith(true);
    });

    it('cancels without a reload when nothing was saved', async () => {
        const { component, close } = setup({
            saveResource: () => Promise.reject(new Error()),
            saveErrorMessage: () => 'failed',
        });

        await component.save();
        component.cancel();

        expect(close).toHaveBeenCalledWith(undefined);
    });

    it('leaves a failed save unhandled without an error message config', async () => {
        const error = new Error('rejected');
        const { component, close } = setup({
            saveResource: () => Promise.reject(error),
        });

        await expect(component.save()).rejects.toBe(error);

        expect(component.saveFailed).toBe(false);
        expect(close).not.toHaveBeenCalled();
    });
});
