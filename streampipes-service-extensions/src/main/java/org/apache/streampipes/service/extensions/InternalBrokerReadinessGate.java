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

import org.apache.streampipes.messaging.internal.BrokerConnectionCheck;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.service.base.health.ServiceHealthState;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Gates the readiness of a starting extension service on reaching the internal broker.
 *
 * <p>Checks the broker until the first check succeeds. Startup waits for the gate
 * ({@link #awaitOpen()}) before it starts the control-plane receiver and completes the
 * readiness handshake with core, so core does not route work to the service before. While
 * checks fail, the health endpoint also reports the service as not ready. Core may remove a
 * service that stays unhealthy; if a check failed, the service therefore registers again
 * once the broker is reachable. After that the gate ends: later broker outages do not affect
 * the health, since producers and consumers reconnect on their own and reporting them would
 * make core restore running instances elsewhere.</p>
 */
class InternalBrokerReadinessGate implements AutoCloseable {

  static final String HEALTH_PROBLEM_KEY = "internal-broker-connection";
  static final Duration CHECK_INTERVAL = Duration.ofSeconds(15);
  static final Duration CHECK_TIMEOUT = Duration.ofSeconds(5);

  private static final Logger LOG = LoggerFactory.getLogger(InternalBrokerReadinessGate.class);

  private final BrokerConnectionCheck check;
  private final String brokerDescription;
  private final ServiceHealthState healthState;
  private final Runnable onReachableAfterFailure;
  private ScheduledExecutorService executor;

  // Only accessed by the check, which never runs concurrently with itself.
  private boolean failed;
  private boolean reregistrationPending;
  private final CountDownLatch opened = new CountDownLatch(1);

  InternalBrokerReadinessGate(BrokerConnectionCheck check,
                              String brokerDescription,
                              ServiceHealthState healthState,
                              Runnable onReachableAfterFailure) {
    this.check = check;
    this.brokerDescription = brokerDescription;
    this.healthState = healthState;
    this.onReachableAfterFailure = onReachableAfterFailure;
  }

  /**
   * Starts checking the broker, if its module provides a connection check.
   *
   * @param onReachableAfterFailure runs when the broker is reachable after a failed check;
   *                                retried with the next check if it fails
   */
  static Optional<InternalBrokerReadinessGate> start(InternalBroker broker, Runnable onReachableAfterFailure) {
    var settings = broker.getSettings();
    var description = settings.protocolId() + " " + settings.endpoints();
    return broker.connectionCheck().map(check -> {
      var gate = new InternalBrokerReadinessGate(
          check, description, ServiceHealthState.INSTANCE, onReachableAfterFailure);
      gate.schedule();
      return gate;
    });
  }

  private synchronized void schedule() {
    executor = Executors.newSingleThreadScheduledExecutor(
        Thread.ofVirtual().name("streampipes-internal-broker-check").factory());
    executor.scheduleWithFixedDelay(this::runCheck, 0, CHECK_INTERVAL.toMillis(), TimeUnit.MILLISECONDS);
  }

  /**
   * Whether the broker was reached and the gate has ended.
   */
  boolean isOpen() {
    return opened.getCount() == 0;
  }

  /**
   * Blocks until the broker was reached.
   *
   * @throws IllegalStateException if interrupted while waiting
   */
  void awaitOpen() {
    try {
      opened.await();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while waiting for the internal broker", e);
    }
  }

  void runCheck() {
    if (isOpen()) {
      return;
    }
    try {
      check.check(CHECK_TIMEOUT);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return;
    } catch (Exception e) {
      // Includes runtime exceptions: an exception must not end the scheduled checks.
      onUnreachable(e);
      return;
    }
    onReachable();
  }

  private void onUnreachable(Throwable cause) {
    if (!failed) {
      LOG.warn("Internal broker {} is not reachable ({}); reporting this service as not ready until it is",
          brokerDescription, describe(cause));
    }
    failed = true;
    healthState.reportProblem(HEALTH_PROBLEM_KEY, "Internal broker is not reachable");
  }

  private void onReachable() {
    if (failed) {
      failed = false;
      reregistrationPending = true;
      healthState.clearProblem(HEALTH_PROBLEM_KEY);
      LOG.info("Internal broker {} is reachable", brokerDescription);
    }
    if (reregistrationPending) {
      try {
        onReachableAfterFailure.run();
        reregistrationPending = false;
      } catch (RuntimeException e) {
        LOG.warn("Could not refresh the service registration after the internal broker became reachable; "
            + "retrying with the next check", e);
        return;
      }
    }
    opened.countDown();
    stopChecks();
  }

  private static String describe(Throwable cause) {
    var root = cause;
    while (root.getCause() != null && root.getCause() != root) {
      root = root.getCause();
    }
    return root.getClass().getSimpleName() + (root.getMessage() == null ? "" : ": " + root.getMessage());
  }

  private synchronized void stopChecks() {
    if (executor != null) {
      // Called from the check itself: let it finish, cancel further runs.
      executor.shutdown();
      executor = null;
    }
  }

  @Override
  public synchronized void close() {
    if (executor != null) {
      executor.shutdownNow();
      executor = null;
    }
  }
}
