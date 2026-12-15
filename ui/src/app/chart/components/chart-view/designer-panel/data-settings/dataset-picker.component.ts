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
    viewChild,
    computed,
    inject,
    input,
    output,
    signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatIcon } from '@angular/material/icon';
import { MatButton, MatIconButton } from '@angular/material/button';
import {
    MatFormField,
    MatPrefix,
    MatSuffix,
} from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { DatasetSummaryDto, SpAsset } from '@streampipes/platform-services';
import { SpAssetBrowserService } from '@streampipes/shared-ui';
import { DesignerPickerComponent } from '../designer-picker.component';

interface DatasetAssetOption {
    id: string;
    label: string;
    paths: Map<string, string[]>;
}

@Component({
    selector: 'sp-dataset-picker',
    templateUrl: './dataset-picker.component.html',
    styleUrl: './dataset-picker.component.scss',
    imports: [
        DesignerPickerComponent,
        MatIcon,
        MatButton,
        MatIconButton,
        MatFormField,
        MatPrefix,
        MatSuffix,
        MatInput,
        TranslatePipe,
    ],
})
export class DatasetPickerComponent {
    readonly availableDatasets = input.required<DatasetSummaryDto[]>();
    readonly current = input<string>();
    readonly selected = output<DatasetSummaryDto>();
    readonly cleared = output<void>();
    readonly open = signal(false);
    readonly search = signal('');
    readonly browsingAssets = signal(false);
    readonly confirmingClear = signal(false);
    private readonly assetData = toSignal(
        inject(SpAssetBrowserService).assetData$,
    );
    readonly datasetAssets = computed(() => {
        const datasetIds = new Set(
            this.availableDatasets().map(dataset => dataset.elementId),
        );
        const options: DatasetAssetOption[] = [];
        const visit = (
            asset: SpAsset,
            parentPath: string,
        ): Map<string, string[]> => {
            const label = parentPath
                ? parentPath + ' / ' + asset.assetName
                : asset.assetName;
            const paths = new Map<string, string[]>();
            for (const link of asset.assetLinks ?? []) {
                if (
                    link.linkType === 'dataset' &&
                    datasetIds.has(link.resourceId)
                ) {
                    paths.set(link.resourceId, [label]);
                }
            }
            for (const child of asset.assets ?? []) {
                for (const [id, childPaths] of visit(child, label)) {
                    paths.set(id, [...(paths.get(id) ?? []), ...childPaths]);
                }
            }
            if (paths.size) options.push({ id: asset.assetId, label, paths });
            return paths;
        };
        for (const asset of this.assetData()?.assets ?? []) {
            visit(asset, '');
        }
        return options.sort((a, b) => a.label.localeCompare(b.label));
    });
    readonly selectedAssetId = signal<string | undefined>(undefined);
    readonly selectedAsset = computed(() =>
        this.datasetAssets().find(asset => asset.id === this.selectedAssetId()),
    );

    readonly filteredAssets = computed(() => {
        const query = this.search().trim().toLocaleLowerCase();
        return this.datasetAssets().filter(asset =>
            asset.label.toLocaleLowerCase().includes(query),
        );
    });
    readonly filteredDatasets = computed(() => {
        const asset = this.selectedAsset();
        const query = this.search().trim().toLocaleLowerCase();
        return this.availableDatasets().filter(
            dataset =>
                (!asset || asset.paths.has(dataset.elementId)) &&
                dataset.measureName.toLocaleLowerCase().includes(query),
        );
    });

    resetSearch(browse = false, assetId?: string): void {
        this.search.set('');
        this.browsingAssets.set(browse);
        this.selectedAssetId.set(assetId);
        this.confirmingClear.set(false);
    }

    navigate(
        event: KeyboardEvent,
        search: HTMLInputElement,
        list: HTMLElement,
    ): void {
        if (
            event.isComposing ||
            !['ArrowUp', 'ArrowDown', 'Enter'].includes(event.key)
        )
            return;
        const buttons = Array.from(list.querySelectorAll('button'));
        const i = buttons.indexOf(event.target as HTMLButtonElement);
        if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
            event.preventDefault();
            const next = i + (event.key === 'ArrowDown' ? 1 : -1);
            if (next === -1) search.focus();
            else buttons[next]?.focus();
        } else if (event.key === 'Enter' && event.target === search) {
            event.preventDefault();
            buttons[0]?.click();
        }
    }
    private readonly picker = viewChild.required(DesignerPickerComponent);
    focus(): void {
        this.picker().focus();
    }
}
