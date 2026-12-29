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

import { TestBed } from '@angular/core/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { expect, it, vi } from 'vitest';
import { ConfigureFieldsPreviewComponent } from './configure-fields-preview.component';

it('compares both events as plain JSON in one panel and refreshes the result', () => {
    TestBed.configureTestingModule({ providers: [provideTranslateService()] });
    const fixture = TestBed.createComponent(ConfigureFieldsPreviewComponent);
    const original = { value: '<b>sample</b>' };
    const result = { renamed: original.value };
    fixture.componentRef.setInput('originalPreview', original);
    fixture.componentRef.setInput('resultPreview', result);
    const refresh = vi.fn();
    fixture.componentInstance.refreshPreviewEmitter.subscribe(refresh);
    fixture.detectChanges();

    const panels = fixture.nativeElement.querySelectorAll(
        'sp-basic-inner-panel',
    );
    expect(panels).toHaveLength(1);
    const previews = panels[0].querySelectorAll('pre');
    expect(previews).toHaveLength(2);
    expect(JSON.parse(previews[0].textContent)).toEqual(original);
    expect(JSON.parse(previews[1].textContent)).toEqual(result);
    panels[0]
        .querySelector('[data-cy="connect-schema-update-preview-btn"]')
        .click();
    expect(refresh).toHaveBeenCalledTimes(1);
});
