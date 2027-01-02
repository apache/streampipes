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
    ChangeDetectionStrategy,
    Component,
    inject,
    Input,
    OnInit,
} from '@angular/core';
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { catchError, forkJoin, of } from 'rxjs';
import {
    AdapterDescription,
    AdapterService,
    AssetConstants,
    AssetLinkType,
    GenericStorageService,
    PipelineElementService,
    SpDataStream,
} from '@streampipes/platform-services';
import {
    FeatureCardHeaderComponent,
    FeatureCardMetaSectionComponent,
    FeatureCardPlaceholderComponent,
    PipelineElementRuntimeInfoComponent,
    SpOverviewCardFactComponent,
    SpOverviewCardFactsComponent,
} from '@streampipes/shared-ui';

@Component({
    selector: 'sp-data-stream-feature-card',
    templateUrl: './data-stream-feature-card.component.html',
    styleUrls: ['./data-stream-feature-card.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        TranslatePipe,
        FeatureCardHeaderComponent,
        FeatureCardMetaSectionComponent,
        FeatureCardPlaceholderComponent,
        PipelineElementRuntimeInfoComponent,
        SpOverviewCardFactComponent,
        SpOverviewCardFactsComponent,
    ],
})
export class DataStreamFeatureCardComponent implements OnInit {
    @Input()
    resourceId: string;

    @Input()
    onClose?: () => void;

    stream: SpDataStream;
    assetLinkType: AssetLinkType;
    adapter: AdapterDescription;
    detailsLink: string[] = [];
    failed = false;

    private adapterService = inject(AdapterService);
    private genericStorageService = inject(GenericStorageService);
    private pipelineElementService = inject(PipelineElementService);
    private router = inject(Router);

    ngOnInit(): void {
        forkJoin([
            this.pipelineElementService.getDataStreamByElementId(
                this.resourceId,
            ),
            this.genericStorageService.getAllDocuments(
                AssetConstants.ASSET_LINK_TYPES_DOC_NAME,
            ),
        ]).subscribe({
            next: ([stream, assetLinkTypes]) => {
                this.stream = stream;
                this.failed = !stream;
                this.assetLinkType = assetLinkTypes.find(
                    link => link.linkType === 'data-stream',
                );
                this.loadAdapter(stream?.correspondingAdapterId);
            },
            error: () => (this.failed = true),
        });
    }

    navigateToAdapter(): void {
        this.onClose?.();
        this.router.navigate(this.detailsLink);
    }

    /**
     * Streams have no page of their own, so the details lead to the adapter
     * that produces them. Other streams, and adapters the user may not read,
     * offer no details.
     */
    private loadAdapter(adapterId?: string): void {
        if (!adapterId) {
            return;
        }
        this.adapterService
            .getAdapter(adapterId)
            .pipe(catchError(() => of(undefined)))
            .subscribe(adapter => {
                if (adapter) {
                    this.adapter = adapter;
                    this.detailsLink = [
                        'connect',
                        'details',
                        adapterId,
                        'data',
                    ];
                }
            });
    }
}
