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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InternalBrokersTest {

  private static final BrokerConnectionSettings NATS =
      new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222")));

  @AfterEach
  void reset() {
    InternalBrokers.INSTANCE.reset();
  }

  @Test
  void firstConfigurationIsActive() {
    assertEquals(InternalBrokers.ConfigurationResult.CONFIGURED, InternalBrokers.INSTANCE.configure(broker(NATS)));
    assertEquals(NATS, InternalBrokers.INSTANCE.get().getSettings());
  }

  @Test
  void equalSettingsAreUnchanged() {
    InternalBrokers.INSTANCE.configure(broker(NATS));

    var result = InternalBrokers.INSTANCE.configure(
        broker(new BrokerConnectionSettings("nats", List.of(URI.create("nats://nats:4222")))));

    assertEquals(InternalBrokers.ConfigurationResult.UNCHANGED, result);
  }

  @Test
  void differentSettingsDoNotReplaceActiveOnes() {
    InternalBrokers.INSTANCE.configure(broker(NATS));

    var result = InternalBrokers.INSTANCE.configure(
        broker(new BrokerConnectionSettings("nats", List.of(URI.create("nats://other:4222")))));

    assertEquals(InternalBrokers.ConfigurationResult.CHANGED, result);
    assertEquals(NATS, InternalBrokers.INSTANCE.get().getSettings());
  }

  @Test
  void accessBeforeConfigurationFails() {
    assertThrows(IllegalStateException.class, InternalBrokers.INSTANCE::get);
  }

  @Test
  void laterBrokerDoesNotReplaceActiveOne() {
    var active = broker(NATS);
    InternalBrokers.INSTANCE.configure(active);

    InternalBrokers.INSTANCE.configure(broker(NATS));

    assertSame(active, InternalBrokers.INSTANCE.get());
  }

  private static InternalBroker broker(BrokerConnectionSettings settings) {
    return new InternalBroker(settings, new RecordingConnector());
  }
}
