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

package org.apache.streampipes.messaging.nats;

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.commons.environment.variable.StringEnvironmentVariable;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NatsInternalBrokerEndpointsTest {

  @Test
  void natsInternalBrokerProvidesItsEndpoints() {
    var endpoints = List.of(URI.create("nats://nats-1:4222"), URI.create("nats://nats-2:4222"));

    assertEquals(Optional.of(endpoints),
        NatsInternalBrokerEndpoints.of(Optional.of(new BrokerConnectionSettings("nats", endpoints))));
  }

  @Test
  void otherOrMissingInternalBrokerProvidesNone() {
    var kafka = new BrokerConnectionSettings("kafka", List.of(URI.create("kafka://kafka:9092")));

    assertTrue(NatsInternalBrokerEndpoints.of(Optional.of(kafka)).isEmpty());
    assertTrue(NatsInternalBrokerEndpoints.of(Optional.empty()).isEmpty());
  }

  @Test
  void serversFormOneUrlList() {
    assertEquals("nats://nats-1:4222,nats://nats-2:4222", NatsInternalBrokerEndpoints.toUrlList(
        List.of(URI.create("nats://nats-1:4222"), URI.create("nats://nats-2:4222"))));
  }

  @Test
  void blankLocalTokenIsAbsent() {
    assertEquals(Optional.of("secret"), NatsInternalBrokerEndpoints.token(environment("secret")));
    assertTrue(NatsInternalBrokerEndpoints.token(environment(" ")).isEmpty());
    assertTrue(NatsInternalBrokerEndpoints.token(environment(null)).isEmpty());
  }

  private static Environment environment(String token) {
    var tokenVariable = mock(StringEnvironmentVariable.class);
    when(tokenVariable.getValueOrDefault()).thenReturn(token);
    var environment = mock(Environment.class);
    when(environment.getNatsToken()).thenReturn(tokenVariable);
    return environment;
  }
}
