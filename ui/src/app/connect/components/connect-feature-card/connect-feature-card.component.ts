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
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { forkJoin } from 'rxjs';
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
    DateFormatService,
    FeatureCardHeaderComponent,
    FeatureCardMetaSectionComponent,
    FeatureCardPlaceholderComponent,
    PipelineElementRuntimeInfoComponent,
    SpOverviewCardFactComponent,
    SpOverviewCardFactsComponent,
    SpStatusLabelComponent,
} from '@streampipes/shared-ui';

@Component({
    selector: 'sp-connect-feature-card',
    templateUrl: './connect-feature-card.component.html',
    styleUrls: ['./connect-feature-card.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        TranslatePipe,
        FeatureCardHeaderComponent,
        FeatureCardMetaSectionComponent,
        FeatureCardPlaceholderComponent,
        PipelineElementRuntimeInfoComponent,
        SpOverviewCardFactComponent,
        SpOverviewCardFactsComponent,
        SpStatusLabelComponent,
    ],
})
export class ConnectFeatureCardComponent implements OnInit {
    @Input()
    resourceId: string;

    @Input()
    onClose?: () => void;

    adapter: AdapterDescription;
    assetLinkType: AssetLinkType;
    streamDescription: SpDataStream;
    failed = false;

    private adapterService = inject(AdapterService);
    private genericStorageService = inject(GenericStorageService);
    private pipelineElementService = inject(PipelineElementService);
    private dateFormatService = inject(DateFormatService);
    private router = inject(Router);

    ngOnInit(): void {
        forkJoin([
            this.adapterService.getAdapter(this.resourceId),
            this.genericStorageService.getAllDocuments(
                AssetConstants.ASSET_LINK_TYPES_DOC_NAME,
            ),
        ]).subscribe({
            next: ([adapter, assetLinkTypes]) => {
                this.adapter = adapter;
                this.assetLinkType = assetLinkTypes.find(
                    link => link.linkType === 'adapter',
                );

                if (adapter?.correspondingDataStreamElementId) {
                    this.pipelineElementService
                        .getDataStreamByElementId(
                            adapter.correspondingDataStreamElementId,
                        )
                        .subscribe(stream => {
                            this.streamDescription = stream;
                        });
                }
            },
            error: () => (this.failed = true),
        });
    }

    formatDate(timestamp?: number): string {
        return this.dateFormatService.formatDate(timestamp);
    }

    getFieldCount(): number {
        return (
            this.streamDescription?.eventSchema?.eventProperties?.length ?? 0
        );
    }

    getOutputStreamName(): string {
        return (
            this.streamDescription?.name ||
            this.adapter?.dataStream?.name ||
            this.adapter?.correspondingDataStreamElementId ||
            '–'
        );
    }

    navigateToAdapter(): void {
        this.onClose?.();
        this.router.navigate(['connect', 'details', this.resourceId, 'data']);
    }
}
