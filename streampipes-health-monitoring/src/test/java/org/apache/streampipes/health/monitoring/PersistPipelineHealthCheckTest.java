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

package org.apache.streampipes.health.monitoring;

import org.apache.streampipes.health.monitoring.model.ActiveResources;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.health.ExtensionInstanceHealth;
import org.apache.streampipes.model.pipeline.PersistPipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistPipelineHealthCheckTest {
  @Test
  void administrativeCleanupRecognizesSinksOwnedByBothProducerTypes() {
    var adapter = new AdapterDescription();
    var sink = new DataSinkInvocation();
    sink.setElementId("sp:sink:adapter-output");
    sink.setSelectedServiceId("extension");
    var child = new PersistPipeline();
    child.setActions(List.of(sink));
    adapter.setPersistPipelines(List.of(child));
    var otherSink = new DataSinkInvocation();
    otherSink.setSelectedServiceId("extension");
    otherSink.setElementId("sp:sink:ai-output");
    var otherChild = new PersistPipeline();
    otherChild.setActions(List.of(otherSink));
    var resources = new ActiveResources(List.of(), List.of(), List.of(adapter), List.of());
    var provider = new ResourceProvider(null, null, null, List.of(() -> Stream.of(otherChild)));

    assertEquals(Set.of("adapter-output", "ai-output"), provider.ownedSinkInstanceIds(resources, "extension"));
    assertTrue(provider.ownedSinkInstanceIds(resources, "other-extension").isEmpty());
  }

  @Test
  void parentReflectsMissingSinkAndRecovery() {
    var adapter = new AdapterDescription();
    var child = new PersistPipeline();
    var sink = new DataSinkInvocation();
    sink.setElementId("sp:sink:instance");
    sink.setSelectedServiceId("extension");
    child.setActions(List.of(sink));
    child.setRunning(true);
    adapter.setPersistPipelines(List.of(child));

    var missing = new PersistPipelineHealthCheck(Map.of(), id -> Optional.empty());
    assertTrue(missing.update(adapter.getPersistPipelines()));
    assertEquals(PipelineHealthStatus.FAILURE, adapter.getPersistPipelineHealth());
    assertFalse(missing.update(adapter.getPersistPipelines()));

    assertFalse(missing.markMissingSinksStopped(adapter.getPersistPipelines()));
    var healthy = new PersistPipelineHealthCheck(Map.of(), id ->
        Optional.of(new ExtensionInstanceHealth(Map.of(), Set.of("instance"))));
    assertTrue(healthy.update(adapter.getPersistPipelines()));
    assertEquals(PipelineHealthStatus.OK, adapter.getPersistPipelineHealth());
    assertTrue(child.getPipelineNotifications().isEmpty());

    var confirmedMissing = new PersistPipelineHealthCheck(Map.of(), id ->
        Optional.of(new ExtensionInstanceHealth(Map.of(), Set.of())));
    assertTrue(confirmedMissing.update(adapter.getPersistPipelines()));
    assertTrue(confirmedMissing.markMissingSinksStopped(adapter.getPersistPipelines()));
    assertFalse(child.isRunning());
    assertEquals(PipelineHealthStatus.FAILURE, adapter.getPersistPipelineHealth());
  }
}
