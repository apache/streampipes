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

import { ChangeDetectionStrategy, Component, OnInit } from '@angular/core';
import { ManagedOutputsComponent } from '../../../../editor/components/output-sinks/managed-outputs.component';
import { SpAdapterDetailsLayoutComponent } from '../adapter-details-layout/adapter-details-layout.component';
import { SpAbstractAdapterDetailsDirective } from '../abstract-adapter-details.directive';

@Component({
    selector: 'sp-adapter-details-outputs',
    templateUrl: './adapter-details-outputs.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [SpAdapterDetailsLayoutComponent, ManagedOutputsComponent],
})
export class SpAdapterDetailsOutputsComponent
    extends SpAbstractAdapterDetailsDirective
    implements OnInit
{
    ngOnInit(): void {
        super.onInit();
    }

    onAdapterLoaded(): void {
        this.updateDetailsBreadcrumb('outputs');
    }

    get url(): string {
        return this.adapterService.outputsUrl(this.currentAdapterId);
    }

    readonly loadOutputStatus = (id: string) =>
        this.adapterService.getOutputStatus(this.currentAdapterId, id);
}
