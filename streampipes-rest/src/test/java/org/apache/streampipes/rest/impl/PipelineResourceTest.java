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

package org.apache.streampipes.rest.impl;

import org.apache.streampipes.model.graph.DataProcessorDescription;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.shared.exception.SpNotificationException;
import org.apache.streampipes.sdk.StaticProperties;
import org.apache.streampipes.sdk.helpers.Alternatives;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PipelineResourceTest {

  @Test
  void rejectsOutOfRangeWritesEvenWhenTheRequestOmitsTheDeclaredMinimum() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var descriptions = mock(IPipelineElementDescriptionStorage.class);
    var resource = new PipelineResource(null, resources, null, descriptions, null);
    var window = Labels.withId("window");
    var length = Labels.withId("length");
    var size = StaticProperties.integerFreeTextProperty(Labels.withId("size"), 1, null);
    var description = new DataProcessorDescription();
    description.setStaticProperties(List.of(StaticProperties.alternatives(window, Alternatives.from(length, size))));
    when(descriptions.getDataProcessorById("processor")).thenReturn(description);
    when(resources.managePipelines().getDb().getElementById("pipeline")).thenReturn(new Pipeline());

    var processor = new DataProcessorInvocation();
    processor.setBelongsTo("processor");
    processor.setStaticProperties(List.of(StaticProperties.alternatives(window,
        Alternatives.from(length, FreeTextStaticProperty.of("size", "0"), true))));
    var pipeline = new Pipeline();
    pipeline.getSepas().add(processor);

    var create = assertThrows(SpNotificationException.class, () -> resource.addPipeline(pipeline));
    var update = assertThrows(SpNotificationException.class, () -> resource.updatePipeline("pipeline", pipeline));
    assertEquals(HttpStatus.BAD_REQUEST, create.getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, update.getStatus());
  }
}
