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

import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.resource.management.SpResourceManager;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

class ManagedPipelineResourceTest {

  @Test
  void managedPipelinesAreVisibleButRejectConfigurationChanges() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var storage = resources.managePipelines().getDb();
    var managed = new Pipeline();
    managed.setPipelineId("output");
    managed.setManagedBy(new ManagingResource("adapter", "adapter-1"));
    var standalone = new Pipeline();
    when(storage.getElementById("missing")).thenReturn(null);
    when(storage.getElementById("output")).thenReturn(managed);
    when(storage.findAll()).thenReturn(List.of(standalone, managed));
    var resource = new PipelineResource(null, resources, null, null, null);

    assertEquals(List.of(standalone, managed), resource.get());
    assertEquals(managed, resource.getElement("output").getBody());
    assertEquals(List.of(), resource.getPipelineStatus("output"));
    assertThrows(ResponseStatusException.class, () -> resource.getElement("missing"));
    assertThrows(ResponseStatusException.class, () -> resource.addPipeline(managed));
    assertThrows(ResponseStatusException.class, () -> resource.start("missing"));
    assertThrows(ResponseStatusException.class, () -> resource.stop("missing", true));
    assertThrows(ResponseStatusException.class, () -> resource.updatePipeline("output", standalone));
    assertThrows(ResponseStatusException.class, () -> resource.delete("output"));
  }

  @Test
  void managedPipelinesAllowStartAndStop() {
    var resources = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    var managed = new Pipeline();
    managed.setPipelineId("output");
    managed.setManagedBy(new ManagingResource("adapter", "adapter-1"));
    try (var managers = mockConstruction(PipelineManager.class)) {
      var resource = new PipelineResource(null, resources, null, null, null) {
        @Override
        protected String getAuthenticatedUserSid() {
          return "user";
        }
      };
      var manager = managers.constructed().getLast();
      var started = mock(PipelineOperationStatus.class);
      var stopped = mock(PipelineOperationStatus.class);
      when(manager.getPipeline("output")).thenReturn(managed);
      when(manager.startPipeline("output", null, "user")).thenReturn(started);
      when(manager.stopPipeline("output", true, null, "user")).thenReturn(stopped);

      assertEquals(started, resource.start("output").getBody());
      assertEquals(stopped, resource.stop("output", true).getBody());
    }
  }
}
