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
    LinkageData,
    Permission,
    SpAssetTreeNode,
} from '@streampipes/platform-services';
import { Observable } from 'rxjs';

export type ObjectManageDialogSaveMode = 'deferred' | 'immediate';

/**
 * Result of `saveResource` when the resource had no changes and nothing was
 * stored. The dialog then goes on with permissions and asset links, but does
 * not report the resource as saved.
 */
export const OBJECT_MANAGE_RESOURCE_UNCHANGED = 'resource-unchanged';

export interface ObjectManageDialogResource {
    _id?: string;
    elementId?: string;
    title?: string;
    name?: string;
    measureName?: string;
    description?: string;
    updatedAt?: number;
    lastModified?: number;
}

export interface ObjectManageDialogResourceConfig<
    TResource extends ObjectManageDialogResource = ObjectManageDialogResource,
> {
    resourceLabel?: string;
    nameLabel?: string;
    descriptionLabel?: string;
    idProperty?: '_id' | 'elementId';
    nameProperty?: 'title' | 'name' | 'measureName';
    descriptionProperty?: string;
    showResourceFields?: boolean;
    resourceNameReadonly?: boolean;
    showResourceDescription?: boolean;
    showAssetLinking?: boolean;
    assetLinkType?: string;
    assetLinkCheckboxLabel?: string;
    resolveAssetLinks?: (resource: TResource) => Promise<LinkageData[]>;
    /**
     * Stores the resource in an immediate save. Resolve to `false` to abort
     * the save, to `OBJECT_MANAGE_RESOURCE_UNCHANGED` if nothing had to be
     * stored; any other value means the resource was stored.
     */
    saveResource?: (
        resource: TResource,
    ) => Observable<unknown> | Promise<unknown>;
    /**
     * Opt-in error display for immediate saves. When set, a failed save keeps
     * the dialog open and shows an error with the message returned here
     * (undefined shows the error without a message). When not set, the error
     * is not handled by the dialog.
     */
    saveErrorMessage?: (error: unknown) => string | undefined;
}

export interface ObjectManageDialogResult<
    TResource extends ObjectManageDialogResource = ObjectManageDialogResource,
> {
    resource: TResource;
    nb?: TResource;
    permission?: Permission;
    selectedAssets: SpAssetTreeNode[];
    deselectedAssets: SpAssetTreeNode[];
    originalAssets: SpAssetTreeNode[];
    addToAssets: boolean;
}
