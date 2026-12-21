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

package org.apache.streampipes.loadbalance.placement;

import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceStatus;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtensionPlacementTest {

  private static final String APP_ID = "org.example.sink";
  private static final SpServiceTag SINK_TAG = SpServiceUrlProvider.DATA_SINK.getServiceTag(APP_ID);
  private static final SpServiceTag EDGE = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "edge");
  private static final SpServiceTag PLANT_A = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "plant-a");

  @Test
  void withoutDesiredTagsEveryHealthyProviderIsACandidate() {
    var central = service("central", SINK_TAG);
    var edge = service("edge", SINK_TAG, EDGE);
    var other = service("other", SpServiceUrlProvider.DATA_SINK.getServiceTag("org.example.other"));

    var candidates = ExtensionPlacement.candidates(List.of(central, edge, other), request());

    assertEquals(List.of(central, edge), candidates);
  }

  @Test
  void desiredTagsAreAHardConstraintAndMustAllMatch() {
    var central = service("central", SINK_TAG);
    var edge = service("edge", SINK_TAG, EDGE);
    var edgePlantA = service("edge-a", SINK_TAG, EDGE, PLANT_A);
    var services = List.of(central, edge, edgePlantA);

    assertEquals(List.of(edge, edgePlantA), ExtensionPlacement.candidates(services, request(EDGE)));
    assertEquals(List.of(edgePlantA), ExtensionPlacement.candidates(services, request(EDGE, PLANT_A)));
  }

  @Test
  void taggedServiceWhichDoesNotProvideTheElementIsNoCandidate() {
    var edgeWithoutSink = service("edge", EDGE);

    assertEquals(List.of(), ExtensionPlacement.candidates(List.of(edgeWithoutSink), request(EDGE)));
  }

  @Test
  void unhealthyServicesAreNoCandidatesAndThereIsNoFallback() {
    var central = service("central", SINK_TAG);
    var edge = service("edge", SINK_TAG, EDGE);
    edge.setStatus(SpServiceStatus.UNHEALTHY);

    assertEquals(List.of(), ExtensionPlacement.candidates(List.of(central, edge), request(EDGE)));
    assertTrue(ExtensionPlacement.canRunOn(edge, request(EDGE)));
  }

  @Test
  void requestWithSystemTagIsNotPlacedAtAll() {
    var service = service("central", SINK_TAG, EDGE);
    var systemTag = SpServiceUrlProvider.ADAPTER.getServiceTag("org.example.adapter");
    service.getTags().add(systemTag);

    var request = request(EDGE, systemTag);

    assertEquals(Set.of(systemTag), ExtensionPlacement.invalidTags(request));
    assertFalse(ExtensionPlacement.canRunOn(service, request));
    assertEquals(List.of(), ExtensionPlacement.candidates(List.of(service), request));
    assertTrue(request.noServiceMessage().contains("cannot be used for placement"));
  }

  @Test
  void missingServiceListAndMissingDeploymentConfigurationAreHandled() {
    var sink = new DataSinkInvocation();
    sink.setAppId(APP_ID);
    sink.setDeploymentConfiguration(null);

    var request = PlacementRequest.forPipelineElement(sink);

    assertEquals(SINK_TAG, request.elementTag());
    assertEquals(Set.of(), request.desiredTags());
    assertEquals(List.of(), ExtensionPlacement.candidates(null, request));
  }

  @Test
  void missingServiceEntriesAreSkipped() {
    var central = service("central", SINK_TAG);
    var services = new ArrayList<SpServiceRegistration>();
    services.add(null);
    services.add(central);

    assertEquals(List.of(central), ExtensionPlacement.candidates(services, request()));
  }

  @Test
  void messageNamesElementAndTags() {
    assertEquals(
        "No active extensions service with the service tags [edge, plant-a] provides 'org.example.sink'",
        request(PLANT_A, EDGE).noServiceMessage());
  }

  private static PlacementRequest request(SpServiceTag... desiredTags) {
    return PlacementRequest.of(APP_ID, SpServiceUrlProvider.DATA_SINK, Set.of(desiredTags));
  }

  static SpServiceRegistration service(String id, SpServiceTag... tags) {
    var service = new SpServiceRegistration();
    service.setSvcId(id);
    service.setStatus(SpServiceStatus.HEALTHY);
    service.setTags(new HashSet<>(Arrays.asList(tags)));
    return service;
  }
}
