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
import org.apache.streampipes.commons.exceptions.SpHttpErrorStatusCode;
import org.apache.streampipes.model.extensions.svcdiscovery.InternalBrokerDefaults;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistrationResponse;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CoreRequestSubmitterTest {

  @Test
  void acceptedRegistrationAppliesBrokerConfiguration() {
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);
    var registration = new SpServiceRegistration();
    var response = new SpServiceRegistrationResponse(
        new InternalBrokerDefaults("nats", List.of("nats://nats:4222")));
    when(client.adminApi().registerService(registration)).thenReturn(response);

    var configurator = mock(InternalBrokerConfigurator.class);

    var result = new CoreRequestSubmitter(configurator).submitRegistrationRequest(client, registration);

    assertSame(response, result);
    verify(configurator).apply(response);
  }

  @Test
  void rejectedRegistrationFailsWithoutRetry() {
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);
    var registration = new SpServiceRegistration();
    when(client.adminApi().registerService(registration))
        .thenThrow(new SpHttpErrorStatusCode("400 - does not support 'nats'", 400));

    var configurator = mock(InternalBrokerConfigurator.class);

    var e = assertThrows(IllegalStateException.class,
        () -> new CoreRequestSubmitter(configurator).submitRegistrationRequest(client, registration));

    assertTrue(e.getMessage().contains("rejected"));
    verify(client.adminApi(), times(1)).registerService(registration);
    verify(configurator, never()).apply(any());
  }

  @Test
  void migrationRequestIsNotRetriedOnceRegistrationTriggersExit() {
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);
    var admin = client.adminApi();
    var registration = new SpServiceRegistration();
    doThrow(new RuntimeException("core not ready"))
        .when(admin).registerMigrations(any(), eq("service-1"));
    var exiting = new AtomicBoolean();
    var configurator = mock(InternalBrokerConfigurator.class);
    // The registration finds a changed internal broker configuration.
    doAnswer(invocation -> {
      exiting.set(true);
      return null;
    }).when(configurator).apply(any());

    try (var exit = mockStatic(ServiceExit.class)) {
      exit.when(ServiceExit::isExiting).thenAnswer(invocation -> exiting.get());
      new CoreRequestSubmitter(configurator).submitMigrationRequest(client, List.of(), "service-1", registration);
    }

    verify(admin, times(1)).registerMigrations(List.of(), "service-1");
    verify(client.adminApi(), times(1)).registerService(registration);
  }

  @Test
  void migrationRequestIsRetriedAfterRegisteringAgain() {
    var client = mock(StreamPipesClient.class, RETURNS_DEEP_STUBS);
    var admin = client.adminApi();
    var registration = new SpServiceRegistration();
    doThrow(new RuntimeException("core not ready"))
        .doNothing()
        .when(admin).registerMigrations(any(), eq("service-1"));

    new CoreRequestSubmitter(mock(InternalBrokerConfigurator.class))
        .submitMigrationRequest(client, List.of(), "service-1", registration);

    verify(admin, times(2)).registerMigrations(List.of(), "service-1");
    verify(client.adminApi(), times(1)).registerService(registration);
  }
}
