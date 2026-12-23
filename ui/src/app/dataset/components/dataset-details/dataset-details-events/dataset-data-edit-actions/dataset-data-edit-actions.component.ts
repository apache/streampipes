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
    EventEmitter,
    Input,
    Output,
} from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { TranslatePipe } from '@ngx-translate/core';
import { SpSpinnerComponent } from '@streampipes/shared-ui';

/** The actions that change the data of a dataset. It only reports what the user asked for. */
@Component({
    selector: 'sp-dataset-data-edit-actions',
    templateUrl: './dataset-data-edit-actions.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatButton, MatIcon, SpSpinnerComponent, TranslatePipe],
})
export class DatasetDataEditActionsComponent {
    @Input()
    saving = false;

    /** Number of changed values that are not saved yet. */
    @Input()
    pendingChangeCount = 0;

    @Input()
    selectedRowCount = 0;

    /** The dataset has a column in which text can be replaced. */
    @Input()
    replaceAvailable = false;

    @Output()
    discard = new EventEmitter<void>();

    @Output()
    save = new EventEmitter<void>();

    @Output()
    deleteRows = new EventEmitter<void>();

    @Output()
    replace = new EventEmitter<void>();
}
