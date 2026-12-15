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
import {
    HttpTestingController,
    provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { expect, it } from 'vitest';
import { DatalakeRestService } from './datalake-rest.service';

it('loads only requested tag keys and returns the JSON response as a map', async () => {
    TestBed.configureTestingModule({
        providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const service = TestBed.inject(DatalakeRestService);
    const http = TestBed.inject(HttpTestingController);
    expect(await firstValueFrom(service.getTagValues('line/A', []))).toEqual(
        new Map(),
    );
    http.verify();
    const tags = firstValueFrom(service.getTagValues('line/A', ['a&b']));
    const request = http.expectOne(r => r.url.endsWith('/line%2FA/tags'));
    expect(request.request.urlWithParams).toContain('fields=a%26b');
    request.flush({ 'a&b': ['007'] });
    expect((await tags).get('a&b')).toEqual(['007']);
    http.verify();
});
