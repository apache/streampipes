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

import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.health.monitoring.model.ActiveResources;
import org.apache.streampipes.health.monitoring.model.HealthCheckData;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceStatus;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PipelineHealthCheckPlacementTest {

  private static final String APP_ID = "org.example.processor";
  private static final SpServiceTag EDGE = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "edge");

  private final SpServiceRegistration central = service("central");
  private final SpServiceRegistration edge = service("edge", EDGE);
  private final ISpServiceDiscovery serviceDiscovery = mock(ISpServiceDiscovery.class);
  private PipelineHealthCheck healthCheck;

  @BeforeEach
  void setUp() {
    var resourceManager = mock(SpResourceManager.class);
    when(resourceManager.getServiceDiscovery()).thenReturn(serviceDiscovery);
    when(serviceDiscovery.findAll()).thenReturn(List.of(central, edge));
    healthCheck = new PipelineHealthCheck(null, null, null, resourceManager);
  }

  @Test
  void restrictedElementIsRecoveredOnAMatchingService() throws NoServiceEndpointsAvailableException {
    assertSame(edge, healthCheck.selectRecoveryService(processor(Set.of(EDGE))));
  }

  @Test
  void unrestrictedElementIsRecoveredOnAnyProvider() throws NoServiceEndpointsAvailableException {
    assertSame(central, healthCheck.selectRecoveryService(processor(Set.of())));
  }

  @Test
  void restrictedElementIsNotRecoveredElsewhereWhenItsServiceIsUnhealthy() {
    edge.setStatus(SpServiceStatus.UNHEALTHY);

    assertThrows(
        NoServiceEndpointsAvailableException.class,
        () -> healthCheck.selectRecoveryService(processor(Set.of(EDGE))));
  }

  @Test
  void failedRecoveryNotificationNamesTheMissingServiceTags() {
    edge.setStatus(SpServiceStatus.UNHEALTHY);
    var processor = processor(Set.of(EDGE));
    processor.setElementId("urn:streampipes.org:spi:processor-instance");
    processor.setName("Processor");
    var pipeline = new Pipeline();
    pipeline.setPipelineId("pipeline-id");
    pipeline.setName("Pipeline");
    pipeline.setRunning(true);
    pipeline.setSepas(List.of(processor));

    var pipelineStorage = mock(IPipelineStorage.class);
    when(pipelineStorage.getElementById("pipeline-id")).thenReturn(pipeline);
    var resourceProvider = new ResourceProvider(pipelineStorage, null, null);
    var healthCheckData = new HealthCheckData(
        resourceProvider,
        new ActiveResources(List.of(pipeline), List.of(pipeline), List.of(), List.of()),
        Map.of(),
        Map.of(),
        Set.of()
    );
    var resourceManager = mock(SpResourceManager.class);
    when(resourceManager.getServiceDiscovery()).thenReturn(serviceDiscovery);

    new PipelineHealthCheck(healthCheckData, null, resourceProvider, resourceManager).runCheck();

    assertEquals(PipelineHealthStatus.FAILURE, pipeline.getHealthStatus());
    assertEquals(1, pipeline.getPipelineNotifications().size());
    assertTrue(pipeline.getPipelineNotifications().get(0).endsWith(
        "Pipeline element 'Processor' was not available and could not be restored. "
            + "No active extensions service with the service tags [edge] provides 'org.example.processor'."));
  }

  private static DataProcessorInvocation processor(Set<SpServiceTag> desiredTags) {
    var processor = new DataProcessorInvocation();
    processor.setAppId(APP_ID);
    processor.getDeploymentConfiguration().setDesiredServiceTags(desiredTags);
    return processor;
  }

  private static SpServiceRegistration service(String id, SpServiceTag... customTags) {
    var service = new SpServiceRegistration();
    service.setSvcId(id);
    service.setStatus(SpServiceStatus.HEALTHY);
    var tags = new HashSet<>(Arrays.asList(customTags));
    tags.add(SpServiceUrlProvider.DATA_PROCESSOR.getServiceTag(APP_ID));
    service.setTags(tags);
    return service;
  }
}
