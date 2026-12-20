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

import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokerConnector;
import org.apache.streampipes.messaging.internal.InternalBrokerSettingsResolver;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.extensions.svcdiscovery.InternalBrokerDefaults;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistrationResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InternalBrokerConfiguratorTest {

  private static final InternalBrokerDefaults DEFAULTS =
      new InternalBrokerDefaults("nats", List.of("nats://nats:4222"));
  private static final BrokerConnectionSettings NATS =
      new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222")));

  private final InternalBrokerSettingsResolver resolver = mock(InternalBrokerSettingsResolver.class);
  private final Runnable exitProcess = mock(Runnable.class);
  private final InternalBrokerConfigurator configurator =
      new InternalBrokerConfigurator(resolver, InternalBrokers.INSTANCE, exitProcess);

  @BeforeEach
  void createBrokersFromSettings() {
    when(resolver.createBroker(any())).thenAnswer(invocation ->
        new InternalBroker(invocation.getArgument(0), mock(InternalBrokerConnector.class)));
  }

  @AfterEach
  void reset() {
    InternalBrokers.INSTANCE.reset();
  }

  @Test
  void firstRegistrationConfiguresBroker() {
    when(resolver.resolve(DEFAULTS)).thenReturn(NATS);

    configurator.apply(new SpServiceRegistrationResponse(DEFAULTS));

    assertEquals(NATS, InternalBrokers.INSTANCE.get().getSettings());
    verify(exitProcess, never()).run();
  }

  @Test
  void reRegistrationWithSameSettingsKeepsRunning() {
    when(resolver.resolve(DEFAULTS)).thenReturn(NATS);
    configurator.apply(new SpServiceRegistrationResponse(DEFAULTS));

    configurator.apply(new SpServiceRegistrationResponse(DEFAULTS));

    verify(exitProcess, never()).run();
  }

  @Test
  void changedSettingsKeepActiveBrokerAndExit() {
    var changedDefaults = new InternalBrokerDefaults("nats", List.of("nats://other:4222"));
    when(resolver.resolve(DEFAULTS)).thenReturn(NATS);
    when(resolver.resolve(changedDefaults))
        .thenReturn(new BrokerConnectionSettings("nats", List.of(URI.create("nats://other:4222"))));
    configurator.apply(new SpServiceRegistrationResponse(DEFAULTS));

    configurator.apply(new SpServiceRegistrationResponse(changedDefaults));

    assertEquals(NATS, InternalBrokers.INSTANCE.get().getSettings());
    verify(exitProcess).run();
  }
}
