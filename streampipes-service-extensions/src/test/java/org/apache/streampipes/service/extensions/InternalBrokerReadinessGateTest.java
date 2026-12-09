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
import org.apache.streampipes.service.base.health.ServiceHealthState;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InternalBrokerReadinessGateTest {

  private final ServiceHealthState health = ServiceHealthState.INSTANCE;
  private final Deque<Boolean> reachability = new ArrayDeque<>();
  private final AtomicInteger reregistrations = new AtomicInteger();

  @AfterEach
  void reset() {
    health.clearProblem(InternalBrokerReadinessGate.HEALTH_PROBLEM_KEY);
  }

  @Test
  void reachableBrokerOpensGateWithoutReregistration() {
    var gate = gate(reregistrations::incrementAndGet, true);

    gate.runCheck();

    assertTrue(gate.isOpen());
    assertTrue(health.isHealthy());
    assertEquals(0, reregistrations.get());
  }

  @Test
  void laterOutagesDoNotAffectHealthOnceOpen() {
    var gate = gate(reregistrations::incrementAndGet, true, false);

    gate.runCheck();
    gate.runCheck();

    assertTrue(health.isHealthy());
    assertEquals(1, reachability.size(), "no check runs after the gate opened");
  }

  @Test
  void awaitOpenReturnsOnceBrokerWasReached() throws Exception {
    var gate = gate(reregistrations::incrementAndGet, false, true);
    var waiter = Thread.ofVirtual().start(gate::awaitOpen);

    gate.runCheck();
    assertTrue(waiter.isAlive(), "still waiting while the broker is unreachable");
    gate.runCheck();
    waiter.join(5000);

    assertFalse(waiter.isAlive());
  }

  @Test
  void unreachableBrokerMarksServiceNotReady() {
    var gate = gate(reregistrations::incrementAndGet, false, false);

    gate.runCheck();
    gate.runCheck();

    assertFalse(gate.isOpen());
    assertFalse(health.isHealthy());
    assertTrue(health.getProblems().containsKey(InternalBrokerReadinessGate.HEALTH_PROBLEM_KEY));
    assertEquals(0, reregistrations.get());
  }

  @Test
  void reachableAfterFailureClearsProblemAndRegistersOnce() {
    var gate = gate(reregistrations::incrementAndGet, false, true);

    gate.runCheck();
    gate.runCheck();
    gate.runCheck();

    assertTrue(gate.isOpen());
    assertTrue(health.isHealthy());
    assertEquals(1, reregistrations.get());
  }

  @Test
  void failedReregistrationIsRetriedWithNextCheck() {
    var attempts = new AtomicInteger();
    var gate = gate(() -> {
      if (attempts.incrementAndGet() == 1) {
        throw new IllegalStateException("core unavailable");
      }
    }, false, true, true);

    gate.runCheck();
    gate.runCheck();
    assertFalse(gate.isOpen(), "the gate stays closed until the registration was refreshed");
    gate.runCheck();

    assertTrue(gate.isOpen());
    assertTrue(health.isHealthy());
    assertEquals(2, attempts.get());
  }

  @Test
  void runtimeExceptionOfCheckCountsAsUnreachable() {
    var gate = new InternalBrokerReadinessGate(timeout -> {
      throw new IllegalStateException("broken");
    }, "nats", health, reregistrations::incrementAndGet);

    gate.runCheck();

    assertFalse(health.isHealthy());
  }

  @Test
  void brokerWithoutCheckIsNotMonitored() {
    var connector = mock(InternalBrokerConnector.class);
    when(connector.connectionCheck()).thenReturn(Optional.empty());
    var broker = new InternalBroker(
        new BrokerConnectionSettings("pulsar", List.of(URI.create("pulsar://pulsar:6650"))), connector);

    assertTrue(InternalBrokerReadinessGate.start(broker, () -> { }).isEmpty());
  }

  private InternalBrokerReadinessGate gate(Runnable onReachableAgain, Boolean... results) {
    reachability.addAll(List.of(results));
    return new InternalBrokerReadinessGate(timeout -> {
      if (!reachability.removeFirst()) {
        throw new IOException("Connection refused");
      }
    }, "nats [nats://nats:4222]", health, onReachableAgain);
  }
}
