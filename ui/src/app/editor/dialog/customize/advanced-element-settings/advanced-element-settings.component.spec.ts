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

import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTranslateService, TranslateService } from '@ngx-translate/core';
import {
    ExtensionDeploymentConfiguration,
    SpServiceTag,
} from '@streampipes/platform-services';
import { beforeEach, describe, expect, it } from 'vitest';
import { AdvancedElementSettingsComponent } from './advanced-element-settings.component';

function tag(value: string): SpServiceTag {
    return SpServiceTag.fromData({ prefix: 'CUSTOM', value } as SpServiceTag);
}

function configuration(
    ...selected: SpServiceTag[]
): ExtensionDeploymentConfiguration {
    const config = new ExtensionDeploymentConfiguration();
    config.desiredServiceTags = selected;
    return config;
}

describe('AdvancedElementSettingsComponent', () => {
    let fixture: ComponentFixture<AdvancedElementSettingsComponent>;

    beforeEach(() => {
        TestBed.configureTestingModule({
            providers: [provideHttpClient(), provideTranslateService()],
        });
        const translate = TestBed.inject(TranslateService);
        translate.setTranslation('en', {
            'No running service: {{tags}}': 'No running service: {{tags}}',
            'Service tags: {{tags}}': 'Service tags: {{tags}}',
        });
        translate.use('en');
        fixture = TestBed.createComponent(AdvancedElementSettingsComponent);
        fixture.componentRef.setInput('serviceTags', [tag('edge')]);
    });

    function show(config: ExtensionDeploymentConfiguration): void {
        fixture.componentRef.setInput('deploymentConfiguration', config);
        fixture.detectChanges();
    }

    function header(): HTMLElement {
        return fixture.nativeElement.querySelector(
            'mat-expansion-panel-header',
        );
    }

    function summary(): string {
        return header()
            .querySelector('mat-panel-description')
            .textContent.trim();
    }

    function isExpanded(): boolean {
        return header().getAttribute('aria-expanded') === 'true';
    }

    it('is collapsed and names the default without a restriction', () => {
        show(configuration());

        expect(isExpanded()).toBe(false);
        expect(summary()).toBe('Any available service');
    });

    it('stays collapsed but names the restriction', () => {
        show(configuration(tag('edge')));

        expect(isExpanded()).toBe(false);
        expect(summary()).toBe('Service tags: edge');
    });

    it('opens when no running service has a selected tag', () => {
        show(configuration(tag('edge'), tag('plant-a')));

        expect(isExpanded()).toBe(true);
        expect(summary()).toBe('No running service: plant-a');
    });

    it('opens when a template brings a tag which is not running', () => {
        show(configuration());

        show(configuration(tag('plant-a')));

        expect(isExpanded()).toBe(true);
    });

    it('keeps the panel open when the configuration is replaced', () => {
        show(configuration());
        header().click();
        fixture.detectChanges();

        show(configuration(tag('edge')));

        expect(isExpanded()).toBe(true);
    });

    it('updates the summary when the selection changes', () => {
        const config = configuration();
        show(config);

        config.desiredServiceTags = [tag('edge')];
        fixture.changeDetectorRef.markForCheck();
        fixture.detectChanges();

        expect(summary()).toBe('Service tags: edge');
    });
});
