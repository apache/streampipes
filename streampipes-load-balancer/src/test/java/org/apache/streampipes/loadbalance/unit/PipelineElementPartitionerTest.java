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

package org.apache.streampipes.loadbalance.unit;

import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.deployment.ExtensionDeploymentConfiguration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceStatus;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.svcdiscovery.api.ISpServiceDiscovery;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PipelineElementPartitionerTest {

  private static final String PROCESSOR_APP_ID = "org.example.processor";
  private static final String SINK_APP_ID = "org.example.sink";
  private static final String ADAPTER_APP_ID = "org.example.adapter";
  private static final SpServiceTag EDGE = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "edge");

  private final SpServiceRegistration central = service("central");
  private final SpServiceRegistration edge = service("edge", EDGE);
  private final ISpServiceDiscovery serviceDiscovery = mock(ISpServiceDiscovery.class);

  @Test
  void unrestrictedElementsShareOneUnitOnAllProviders() {
    when(serviceDiscovery.findAll()).thenReturn(List.of(edge, central));

    var result = PipelineElementPartitioner.partitionElements(
        List.of(sink()), List.of(processor()), List.of(), serviceDiscovery);

    assertEquals(1, result.size());
    assertEquals(List.of("central", "edge"), serviceIds(result.getResourceUnits().get(0)));
  }

  @Test
  void restrictedElementGetsItsOwnUnitOnMatchingServicesOnly() {
    when(serviceDiscovery.findAll()).thenReturn(List.of(edge, central));
    var sink = sink();
    restrict(sink.getDeploymentConfiguration());

    var result = PipelineElementPartitioner.partitionElements(
        List.of(sink), List.of(processor()), List.of(), serviceDiscovery);

    Map<String, List<String>> servicesByElement = result.getResourceUnits().stream()
        .collect(Collectors.toMap(
            unit -> unit.getResourceUnit().getElements().get(0).getDom(),
            PipelineElementPartitionerTest::serviceIds));
    assertEquals(
        Map.of("sink", List.of("edge"), "processor", List.of("central", "edge")),
        servicesByElement);
  }

  @Test
  void restrictedElementHasNoServiceWhenTheTaggedServiceIsUnhealthy() {
    edge.setStatus(SpServiceStatus.UNHEALTHY);
    when(serviceDiscovery.findAll()).thenReturn(List.of(edge, central));
    var sink = sink();
    restrict(sink.getDeploymentConfiguration());

    var result = PipelineElementPartitioner.partitionElements(
        List.of(sink), List.of(), List.of(), serviceDiscovery);

    assertEquals(1, result.size());
    assertEquals(List.of(), serviceIds(result.getResourceUnits().get(0)));
  }

  @Test
  void adapterUnitHonoursServiceTags() {
    when(serviceDiscovery.findAll()).thenReturn(List.of(edge, central));
    var adapter = new AdapterDescription();
    adapter.setAppId(ADAPTER_APP_ID);
    restrict(adapter.getDeploymentConfiguration());

    var unit = PipelineElementPartitioner.createAdapterResourceUnit(adapter, serviceDiscovery);

    assertEquals(List.of(edge), unit.getCompatibleServices());
  }

  private static List<String> serviceIds(PipelineElementPartitioner.ResourceUnitWithServices unit) {
    return unit.getCompatibleServices().stream().map(SpServiceRegistration::getSvcId).toList();
  }

  private static void restrict(ExtensionDeploymentConfiguration configuration) {
    configuration.setDesiredServiceTags(Set.of(EDGE));
  }

  private static DataProcessorInvocation processor() {
    var processor = new DataProcessorInvocation();
    processor.setAppId(PROCESSOR_APP_ID);
    processor.setDom("processor");
    return processor;
  }

  private static DataSinkInvocation sink() {
    var sink = new DataSinkInvocation();
    sink.setAppId(SINK_APP_ID);
    sink.setDom("sink");
    sink.setConnectedTo(List.of("processor"));
    return sink;
  }

  private static SpServiceRegistration service(String id, SpServiceTag... customTags) {
    var service = new SpServiceRegistration();
    service.setSvcId(id);
    service.setStatus(SpServiceStatus.HEALTHY);
    var tags = new HashSet<>(Arrays.asList(customTags));
    tags.add(SpServiceUrlProvider.DATA_PROCESSOR.getServiceTag(PROCESSOR_APP_ID));
    tags.add(SpServiceUrlProvider.DATA_SINK.getServiceTag(SINK_APP_ID));
    tags.add(SpServiceUrlProvider.ADAPTER.getServiceTag(ADAPTER_APP_ID));
    service.setTags(tags);
    return service;
  }
}
