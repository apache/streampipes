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

package org.apache.streampipes.service.extensions;

import org.apache.streampipes.client.StreamPipesClient;
import org.apache.streampipes.extensions.api.migration.IModelMigrator;
import org.apache.streampipes.extensions.management.client.StreamPipesClientResolver;
import org.apache.streampipes.extensions.management.model.SpServiceDefinition;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerTopics;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceTransportMode;
import org.apache.streampipes.model.migration.ModelMigratorConfig;
import org.apache.streampipes.nats.extensions.ExtensionBrokerRequestReceiver;

import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StreamPipesExtensionsServiceBaseTest {

  @Test
  void reconnectCompletesReadinessHandshakeWithoutMigrators() {
    assertReconnectHandshake(List.of(), List.of());
  }

  @Test
  void reconnectResubmitsConfiguredMigrations() {
    var migrator = mock(IModelMigrator.class);
    var config = new ModelMigratorConfig("adapter", SpServiceTagPrefix.ADAPTER, 1, 2);
    when(migrator.config()).thenReturn(config);
    assertReconnectHandshake(List.of(migrator), List.of(config));
  }

  private static final List<URI> SERVERS = List.of(URI.create("nats://nats:4222"));
  private static final SpServiceTag NATS_TAG =
      SpServiceTag.create(SpServiceTagPrefix.CUSTOM, ExtensionServiceBrokerTopics.TRANSPORT_TAG_NATS);
  private static final SpServiceTag HTTP_TAG =
      SpServiceTag.create(SpServiceTagPrefix.CUSTOM, ExtensionServiceBrokerTopics.TRANSPORT_TAG_HTTP);

  @Test
  void receiverStartsOnResolvedServersAndKeepsNatsRegistration() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var receiver = receiver(true);
    var registration = registration(NATS_TAG, HTTP_TAG);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);

    try (var resolvers = clientResolvers(client)) {
      service.startControlPlaneReceiver(mock(SpServiceDefinition.class), registration,
          ExtensionServiceTransportMode.DUAL, receiver, Optional.of(SERVERS));
    }

    verify(receiver).start(eq("service-1"), anyString(), eq(SERVERS), any());
    verify(client.adminApi(), never()).registerService(any());
    assertEquals(Set.of(NATS_TAG, HTTP_TAG), registration.getTags());
  }

  @Test
  void dualModeRegistersAgainWithoutNatsWhenReceiverFails() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var registration = registration(NATS_TAG, HTTP_TAG);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);

    try (var resolvers = clientResolvers(client);
         var configurators = mockConstruction(InternalBrokerConfigurator.class)) {
      service.startControlPlaneReceiver(mock(SpServiceDefinition.class), registration,
          ExtensionServiceTransportMode.DUAL, receiver(false), Optional.of(SERVERS));
    }

    assertEquals(Set.of(HTTP_TAG), registration.getTags());
    verify(client.adminApi(), times(1)).registerService(registration);
    verify(client.adminApi(), never()).deregisterService(any());
  }

  @Test
  void natsOnlyModeDeregistersAndFailsWhenReceiverFails() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var registration = registration(NATS_TAG);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);

    try (var resolvers = clientResolvers(client)) {
      assertThrows(IllegalStateException.class, () -> service.startControlPlaneReceiver(
          mock(SpServiceDefinition.class), registration, ExtensionServiceTransportMode.NATS, receiver(false), Optional.of(SERVERS)));
    }

    verify(client.adminApi()).deregisterService("service-1");
    verify(client.adminApi(), never()).registerService(any());
  }

  @Test
  void dualModeWithNonNatsInternalBrokerServesHttpOnly() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var registration = registration(NATS_TAG, HTTP_TAG);
    var receiver = receiver(true);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);

    try (var resolvers = clientResolvers(client);
         var configurators = mockConstruction(InternalBrokerConfigurator.class)) {
      service.startControlPlaneReceiver(mock(SpServiceDefinition.class), registration,
          ExtensionServiceTransportMode.DUAL, receiver, Optional.empty());
    }

    verify(receiver, never()).start(any(), any(), any(), any());
    assertEquals(Set.of(HTTP_TAG), registration.getTags());
    verify(client.adminApi()).registerService(registration);
  }

  @Test
  void natsOnlyModeWithNonNatsInternalBrokerFails() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);

    try (var resolvers = clientResolvers(client)) {
      var e = assertThrows(IllegalStateException.class, () -> service.startControlPlaneReceiver(
          mock(SpServiceDefinition.class), registration(NATS_TAG), ExtensionServiceTransportMode.NATS,
          receiver(true), Optional.empty()));
      assertTrue(e.getMessage().contains("requires NATS as the internal broker"));
    }

    verify(client.adminApi()).deregisterService("service-1");
  }

  @Test
  void registrationRefreshBeforeStartupHandshakeOnlyRegisters() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var registration = registration(HTTP_TAG);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);

    try (var resolvers = clientResolvers(client);
         var configurators = mockConstruction(InternalBrokerConfigurator.class)) {
      service.refreshServiceRegistration(mock(SpServiceDefinition.class), registration);
    }

    verify(client.adminApi()).registerService(registration);
    verify(client.adminApi(), never()).registerMigrations(any(), any());
  }

  @Test
  void registrationRefreshThatTriggersExitSkipsReadinessHandshake() {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var definition = mock(SpServiceDefinition.class);
    when(definition.getMigrators()).thenReturn(List.of());
    var registration = registration(HTTP_TAG);
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);
    var exiting = new AtomicBoolean();

    try (var resolvers = clientResolvers(client);
         var exit = mockStatic(ServiceExit.class);
         // The refreshed registration finds a changed internal broker configuration.
         var configurators = mockConstruction(InternalBrokerConfigurator.class,
             (configurator, context) -> doAnswer(invocation -> {
               exiting.set(true);
               return null;
             }).when(configurator).apply(any()))) {
      exit.when(ServiceExit::isExiting).thenAnswer(invocation -> exiting.get());
      service.completeReadinessHandshake(definition, registration);
      service.refreshServiceRegistration(definition, registration);
    }

    var requests = inOrder(client.adminApi());
    requests.verify(client.adminApi()).registerMigrations(List.of(), "service-1");
    requests.verify(client.adminApi()).registerService(registration);
    requests.verifyNoMoreInteractions();
  }

  private static ExtensionBrokerRequestReceiver receiver(boolean starts) {
    var receiver = mock(ExtensionBrokerRequestReceiver.class);
    when(receiver.start(anyString(), anyString(), any(), any())).thenReturn(starts);
    return receiver;
  }

  private static SpServiceRegistration registration(SpServiceTag... tags) {
    var registration = new SpServiceRegistration();
    registration.setSvcId("service-1");
    registration.setTags(new HashSet<>(List.of(tags)));
    return registration;
  }

  private static MockedConstruction<StreamPipesClientResolver> clientResolvers(StreamPipesClient client) {
    return mockConstruction(StreamPipesClientResolver.class,
        (resolver, context) -> when(resolver.makeStreamPipesClientInstance()).thenReturn(client));
  }

  private void assertReconnectHandshake(List<IModelMigrator<?, ?>> migrators, List<ModelMigratorConfig> configs) {
    var service = mock(StreamPipesExtensionsServiceBase.class, CALLS_REAL_METHODS);
    var definition = mock(SpServiceDefinition.class);
    when(definition.getMigrators()).thenReturn(migrators);
    var registration = new SpServiceRegistration();
    registration.setSvcId("reconnected-service");
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);
    var admin = client.adminApi();

    try (var resolvers = mockConstruction(StreamPipesClientResolver.class,
        (resolver, context) -> when(resolver.makeStreamPipesClientInstance()).thenReturn(client));
         var configurators = mockConstruction(InternalBrokerConfigurator.class)) {
      service.completeReadinessHandshake(definition, registration);
      service.refreshServiceRegistration(definition, registration);

      var requests = inOrder(admin);
      requests.verify(admin).registerMigrations(configs, registration.getSvcId());
      requests.verify(admin).registerService(registration);
      requests.verify(admin).registerMigrations(configs, registration.getSvcId());
      requests.verifyNoMoreInteractions();
      verify(service, never()).afterServiceRegistered(definition, registration);
      // The refreshed registration is checked against the active internal broker configuration.
      var applied = configurators.constructed().stream()
          .mapToLong(configurator -> mockingDetails(configurator).getInvocations().stream()
              .filter(invocation -> invocation.getMethod().getName().equals("apply"))
              .count())
          .sum();
      assertEquals(1, applied);
    }
  }
}
