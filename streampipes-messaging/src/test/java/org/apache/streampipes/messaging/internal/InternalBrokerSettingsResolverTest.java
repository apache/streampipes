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

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.model.extensions.svcdiscovery.InternalBrokerDefaults;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InternalBrokerSettingsResolverTest {

  @Test
  void coreUsesBuiltInDefaultWithoutLocalValues() {
    var resolver = resolver(LocalBrokerEndpoint.fromHostAndPort("nats", "nats", 4222, null, null, "SP_NATS_PORT"));

    var settings = resolver.resolveLocal("nats");

    assertEquals(new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222"))), settings);
  }

  @Test
  void coreFailsForProtocolWithoutBrokerModule() {
    var resolver = new InternalBrokerSettingsResolver(id -> Optional.empty(), null);

    var e = assertThrows(IllegalStateException.class, () -> resolver.resolveLocal("kafka"));
    assertTrue(e.getMessage().contains("SP_PRIORITIZED_PROTOCOL"));
  }

  @Test
  void serviceUsesProtocolAndEndpointsFromCore() {
    var resolver = resolver(LocalBrokerEndpoint.fromHostAndPort("nats", "localhost", 4222, null, null, "SP_NATS_PORT"));

    var settings = resolver.resolve(new InternalBrokerDefaults("nats", List.of("nats://nats:4222")));

    assertEquals(List.of(URI.create("nats://nats:4222")), settings.endpoints());
  }

  @Test
  void serviceAppliesExplicitLocalOverride() {
    var resolver = resolver(LocalBrokerEndpoint.fromHostAndPort("nats", "localhost", 4222, "edge", null, "SP_NATS_PORT"));

    var settings = resolver.resolve(new InternalBrokerDefaults("nats", List.of("nats://nats:4222")));

    assertEquals(List.of(URI.create("nats://edge:4222")), settings.endpoints());
  }

  @Test
  void serviceFailsWithoutDefaultsFromCore() {
    var resolver = resolver(LocalBrokerEndpoint.fromHostAndPort("nats", "nats", 4222, null, null, "SP_NATS_PORT"));

    assertThrows(IllegalStateException.class, () -> resolver.resolve(null));
    assertThrows(IllegalStateException.class, () -> resolver.resolve(new InternalBrokerDefaults()));
  }

  @Test
  void serviceFailsForUnsupportedProtocolFromCore() {
    var resolver = new InternalBrokerSettingsResolver(id -> Optional.empty(), null);

    var e = assertThrows(IllegalStateException.class,
        () -> resolver.resolve(new InternalBrokerDefaults("pulsar", List.of("pulsar://pulsar:6650"))));
    assertTrue(e.getMessage().contains("pulsar"));
  }

  @Test
  void endpointsWithCredentialsAreRejectedWithoutEchoingThem() {
    var resolver = resolver(LocalBrokerEndpoint.fromHostAndPort("nats", "nats", 4222, null, null, "SP_NATS_PORT"));

    var e = assertThrows(IllegalArgumentException.class,
        () -> resolver.resolve(new InternalBrokerDefaults("nats", List.of("nats://user:secret@nats:4222"))));
    assertFalse(e.getMessage().contains("secret"));
  }

  @Test
  void endpointsNeedHostAndPort() {
    assertThrows(IllegalArgumentException.class,
        () -> new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats"))));
    assertThrows(IllegalArgumentException.class,
        () -> new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222/path"))));
    assertThrows(IllegalArgumentException.class,
        () -> new BrokerConnectionSettings("nats", List.of()));
  }

  @Test
  void settingsConvertToRegistrationDefaults() {
    var settings = new BrokerConnectionSettings("kafka", List.of(URI.create("kafka://kafka:9092")));

    var defaults = settings.toRegistrationDefaults();

    assertEquals("kafka", defaults.getProtocolId());
    assertEquals(List.of("kafka://kafka:9092"), defaults.getEndpoints());
  }

  @Test
  void createdBrokerUsesConnectorOfProtocolModule() {
    var resolver = resolver(LocalBrokerEndpoint.fromHostAndPort("nats", "nats", 4222, null, null, "SP_NATS_PORT"));
    var settings = resolver.resolveLocal("nats");

    var broker = resolver.createBroker(settings);
    broker.producer(new SimpleTopicDefinition("events"));

    assertEquals(settings, broker.getSettings());
    assertEquals(List.of("producer:events"), ((RecordingConnector) connectorOf(broker)).calls);
    assertEquals(settings, ((RecordingConnector) connectorOf(broker)).settings);
  }

  @Test
  void createBrokerFailsForProtocolWithoutBrokerModule() {
    var resolver = new InternalBrokerSettingsResolver(id -> Optional.empty(), null);

    assertThrows(IllegalStateException.class, () -> resolver.createBroker(
        new BrokerConnectionSettings("kafka", List.of(URI.create("kafka://kafka:9092")))));
  }

  private static InternalBrokerConnector connectorOf(InternalBroker broker) {
    try {
      var field = InternalBroker.class.getDeclaredField("connector");
      field.setAccessible(true);
      return (InternalBrokerConnector) field.get(broker);
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  private InternalBrokerSettingsResolver resolver(LocalBrokerEndpoint localEndpoint) {
    InternalBrokerSupport support = new InternalBrokerSupport() {
      @Override
      public String getInternalBrokerProtocolId() {
        return "nats";
      }

      @Override
      public LocalBrokerEndpoint readLocalEndpoint(Environment env) {
        return localEndpoint;
      }

      @Override
      public InternalBrokerConnector makeConnector(BrokerConnectionSettings settings, Environment env) {
        return new RecordingConnector(settings);
      }
    };
    return new InternalBrokerSettingsResolver(id -> "nats".equals(id) ? Optional.of(support) : Optional.empty(),
        null);
  }
}
