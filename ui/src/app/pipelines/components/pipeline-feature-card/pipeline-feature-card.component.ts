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
import {
    AssetConstants,
    AssetLinkType,
    GenericStorageService,
    Pipeline,
    PipelineCanvasMetadata,
    PipelineCanvasMetadataService,
    PipelineService,
} from '@streampipes/platform-services';
import { forkJoin } from 'rxjs';
import {
    DateFormatService,
    FeatureCardHeaderComponent,
    FeatureCardPlaceholderComponent,
    SpOverviewCardFactComponent,
    SpOverviewCardFactsComponent,
    SpStatusLabelComponent,
} from '@streampipes/shared-ui';
import { TranslatePipe } from '@ngx-translate/core';
import {
    getPipelineStatus,
    PipelineStatus,
} from '../pipeline-overview/pipeline-status';
import { Router } from '@angular/router';
import { PipelinePreviewComponent } from '../../../pipeline-details/components/preview/pipeline-preview.component';

@Component({
    selector: 'sp-pipeline-feature-card',
    templateUrl: './pipeline-feature-card.component.html',
    styleUrls: ['./pipeline-feature-card.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        FeatureCardHeaderComponent,
        FeatureCardPlaceholderComponent,
        PipelinePreviewComponent,
        SpOverviewCardFactComponent,
        SpOverviewCardFactsComponent,
        SpStatusLabelComponent,
        TranslatePipe,
    ],
})
export class PipelineFeatureCardComponent implements OnInit {
    @Input()
    resourceId: string;

    @Input() onClose?: () => void;

    pipeline: Pipeline;
    pipelineCanvasMetadata: PipelineCanvasMetadata;
    assetLink: AssetLinkType;
    status: PipelineStatus;
    failed = false;

    private pipelineService = inject(PipelineService);
    private pipelineCanvasService = inject(PipelineCanvasMetadataService);
    private genericStorageService = inject(GenericStorageService);
    private dateFormatService = inject(DateFormatService);
    private router = inject(Router);

    ngOnInit() {
        forkJoin([
            this.pipelineService.getPipelineById(this.resourceId),
            this.pipelineCanvasService.getPipelineCanvasMetadata(
                this.resourceId,
            ),
            this.genericStorageService.getAllDocuments(
                AssetConstants.ASSET_LINK_TYPES_DOC_NAME,
            ),
        ]).subscribe({
            next: p => {
                this.pipeline = p[0];
                this.status = getPipelineStatus(this.pipeline);
                this.pipelineCanvasMetadata = p[1]
                    ? p[1]
                    : new PipelineCanvasMetadata();
                this.assetLink = p[2].find(a => a.linkType === 'pipeline');
            },
            error: () => (this.failed = true),
        });
    }

    formatDate(timestamp?: number): string {
        return this.dateFormatService.formatDate(timestamp);
    }

    navigateToPipelines(): void {
        this.onClose();
        setTimeout(() => {
            this.router.navigate(['pipelines', 'details', this.resourceId]);
        }, 500);
    }
}
