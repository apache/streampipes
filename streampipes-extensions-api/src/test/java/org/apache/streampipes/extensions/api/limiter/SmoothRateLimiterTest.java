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

package org.apache.streampipes.extensions.api.limiter;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmoothRateLimiterTest {

  private static final long SECOND = TimeUnit.SECONDS.toNanos(1);
  private static final long MILLI = TimeUnit.MILLISECONDS.toNanos(1);

  private final AtomicLong now = new AtomicLong(1_000_000_000_000L);

  private SmoothRateLimiter limiter(double permitsPerSecond, long warmupNanos) {
    return new SmoothRateLimiter(permitsPerSecond, warmupNanos, now::get);
  }

  private void advance(long nanos) {
    now.addAndGet(nanos);
  }

  @Test
  void requestIsDelayedOnlyByEarlierReservations() {
    var limiter = limiter(10, 0);

    assertEquals(0, limiter.tryReserve(1, 0));
    assertEquals(-1, limiter.tryReserve(1, 0));
    assertEquals(100 * MILLI, limiter.tryReserve(1, 100 * MILLI));
    assertEquals(200 * MILLI, limiter.tryReserve(5, SECOND));
    assertEquals(700 * MILLI, limiter.tryReserve(1, SECOND));
  }

  @Test
  void largeFirstRequestIsAdmittedAndPaidForByTheNext() {
    var limiter = limiter(1, 0);

    assertEquals(0, limiter.tryReserve(1000, 0));
    assertEquals(-1, limiter.tryReserve(1, 999 * SECOND));
    assertEquals(1000 * SECOND, limiter.tryReserve(1, 1000 * SECOND));
  }

  @Test
  void idlePermitsAccumulateForAtMostOneSecond() {
    var limiter = limiter(10, 0);
    advance(5 * SECOND);

    assertEquals(0, limiter.tryReserve(10, 0));
    assertEquals(0, limiter.tryReserve(1, 0));
    assertEquals(-1, limiter.tryReserve(1, 0));
    assertEquals(100 * MILLI, limiter.tryReserve(1, SECOND));
  }

  @Test
  void coldLimiterChargesThreeTimesTheStableInterval() {
    var limiter = limiter(1000, SECOND);

    assertEquals(0, limiter.tryReserve(1, 0));
    // the first permit is charged on the slope just below the cold interval of 3 ms
    assertEquals(2_998_000, limiter.tryReserve(1, SECOND));
  }

  @Test
  void spendingThePermitsAboveTheThresholdTakesTheWarmupPeriod() {
    var limiter = limiter(1000, SECOND);

    assertEquals(0, limiter.tryReserve(500, 0));
    assertEquals(-1, limiter.tryReserve(1, SECOND - 1));
    assertEquals(SECOND, limiter.tryReserve(1, SECOND));

    advance(SECOND);
    // warm: one permit costs the stable interval of 1 ms
    assertEquals(MILLI, limiter.tryReserve(1, SECOND));
  }

  @Test
  void limiterCoolsDownAgainAfterIdling() {
    var limiter = limiter(1000, SECOND);
    limiter.tryReserve(500, 0);
    advance(SECOND);
    limiter.tryReserve(1, 0);
    assertEquals(MILLI, limiter.tryReserve(1, SECOND));

    advance(20 * SECOND);
    assertEquals(0, limiter.tryReserve(1, 0));
    assertEquals(2_998_000, limiter.tryReserve(1, SECOND));
  }

  @Test
  void setRateChangesTheIntervalOfLaterReservations() {
    var limiter = limiter(1, 0);
    assertEquals(1.0, limiter.getRate());

    limiter.setRate(2);

    assertEquals(2.0, limiter.getRate());
    assertEquals(0, limiter.tryReserve(1, 0));
    assertEquals(500 * MILLI, limiter.tryReserve(1, SECOND));
  }

  @Test
  void tinyRequestsAtVeryHighRatesAreStillAccountedFor() {
    var limiter = limiter(1e10, 0);
    for (int i = 0; i < 1000; i++) {
      limiter.tryReserve(1000, SECOND);
    }

    assertEquals(-1, limiter.tryReserve(1, 99 * TimeUnit.MICROSECONDS.toNanos(1)));
    long waitNanos = limiter.tryReserve(1, SECOND);
    assertTrue(waitNanos >= 99_999 && waitNanos <= 100_001, "unexpected wait: " + waitNanos);
  }

  @Test
  void rejectsInvalidArguments() {
    assertThrows(IllegalArgumentException.class, () -> limiter(0, 0));
    assertThrows(IllegalArgumentException.class, () -> limiter(-1, 0));
    assertThrows(IllegalArgumentException.class, () -> limiter(Double.NaN, 0));
    assertThrows(IllegalArgumentException.class, () -> limiter(Double.POSITIVE_INFINITY, 0));
    assertThrows(IllegalArgumentException.class, () -> limiter(1, -1));
    assertThrows(IllegalArgumentException.class, () -> limiter(1, 0).tryReserve(0, SECOND));
  }

  @Test
  void tryAcquireSleepsUntilTheReservationIsReady() throws InterruptedException {
    var limiter = new SmoothRateLimiter(20, 0, TimeUnit.MILLISECONDS);
    assertTrue(limiter.tryAcquire(1, 0, TimeUnit.MILLISECONDS));

    long started = System.nanoTime();
    assertTrue(limiter.tryAcquire(1, 1, TimeUnit.SECONDS));
    long elapsed = System.nanoTime() - started;

    assertTrue(elapsed >= 40 * MILLI, "returned after " + elapsed + " ns");
  }
}
