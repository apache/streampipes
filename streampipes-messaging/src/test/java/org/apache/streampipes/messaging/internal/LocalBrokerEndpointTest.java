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

package org.apache.streampipes.messaging.internal;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalBrokerEndpointTest {

  private static final List<URI> FROM_CORE = List.of(URI.create("nats://nats:4222"));

  @Test
  void endpointsFromCoreAreUsedWithoutLocalValues() {
    var local = natsEndpoint(null, null);

    assertEquals(FROM_CORE, local.applyTo(FROM_CORE));
  }

  @Test
  void builtInDefaultIsUsedOnlyWhenCoreSuppliesNoEndpoint() {
    var local = natsEndpoint(null, null);

    assertEquals(List.of(URI.create("nats://nats-default:4222")), local.applyTo(List.of()));
  }

  @Test
  void explicitHostKeepsPortFromCore() {
    var local = natsEndpoint("edge-nats.example.org", null);

    assertEquals(List.of(URI.create("nats://edge-nats.example.org:4222")),
        local.applyTo(List.of(URI.create("nats://nats:4222"))));
  }

  @Test
  void explicitPortKeepsHostFromCoreInsteadOfBuiltInHost() {
    var local = natsEndpoint(null, "14222");

    assertEquals(List.of(URI.create("nats://nats:14222")), local.applyTo(FROM_CORE));
  }

  @Test
  void explicitHostReplacesListOfEndpoints() {
    var local = natsEndpoint("edge", null);
    var fromCore = List.of(URI.create("nats://nats-1:4222"), URI.create("nats://nats-2:4223"));

    assertEquals(List.of(URI.create("nats://edge:4222")), local.applyTo(fromCore));
  }

  @Test
  void blankLocalValuesInherit() {
    var local = LocalBrokerEndpoint.fromHostAndPort("nats", "nats-default", 4222, null, null, "SP_NATS_PORT");

    assertEquals(FROM_CORE, local.applyTo(FROM_CORE));
  }

  @Test
  void invalidPortNamesTheVariable() {
    var e = assertThrows(IllegalArgumentException.class,
        () -> natsEndpoint(null, "not-a-port"));

    assertTrue(e.getMessage().contains("SP_NATS_PORT"));
  }

  @Test
  void explicitUrlReplacesEndpointsFromCore() {
    var local = LocalBrokerEndpoint.fromUrl("pulsar://localhost:6650", "pulsar+ssl://edge-pulsar:6651");

    assertEquals(List.of(URI.create("pulsar+ssl://edge-pulsar:6651")),
        local.applyTo(List.of(URI.create("pulsar://pulsar:6650"))));
  }

  @Test
  void urlWithSeveralHostsBecomesSeveralEndpoints() {
    assertEquals(
        List.of(URI.create("pulsar://pulsar-1:6650"), URI.create("pulsar://pulsar-2:6650")),
        LocalBrokerEndpoint.splitUrl("pulsar://pulsar-1:6650, pulsar-2:6650/"));
  }

  @Test
  void urlWithoutExplicitValueUsesCoreEndpoints() {
    var local = LocalBrokerEndpoint.fromUrl("pulsar://localhost:6650", null);

    assertEquals(List.of(URI.create("pulsar://pulsar:6650")),
        local.applyTo(List.of(URI.create("pulsar://pulsar:6650"))));
  }

  private LocalBrokerEndpoint natsEndpoint(String explicitHost, String explicitPort) {
    return LocalBrokerEndpoint.fromHostAndPort("nats", "nats-default", 4222, explicitHost, explicitPort,
        "SP_NATS_PORT");
  }

  @Test
  void urlHostsWithoutPortGetTheDefaultPortOfTheirScheme() {
    var local = LocalBrokerEndpoint.fromUrl("pulsar://localhost:6650", "pulsar://p1,p2:7000",
        Map.of("pulsar", 6650));

    assertEquals(List.of(URI.create("pulsar://p1:6650"), URI.create("pulsar://p2:7000")), local.applyTo(List.of()));
  }
}
