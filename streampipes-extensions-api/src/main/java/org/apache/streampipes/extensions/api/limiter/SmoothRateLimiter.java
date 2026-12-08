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

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * A token-bucket rate limiter that hands out permits at a steady rate, with an optional warm-up period.
 *
 * <p>It follows the semantics StreamPipes previously relied on from Guava's {@code RateLimiter}:
 * <ul>
 *   <li>A request is never delayed by its own size, only by the permits reserved before it.
 *   The first request after an idle period is admitted at once, and the next request pays for it.</li>
 *   <li>Without a warm-up period, unused permits accumulate for up to one second and can be spent in a burst.</li>
 *   <li>With a warm-up period, the limiter starts cold: a permit first costs three times the stable interval,
 *   and the cost falls linearly to the stable interval as permits are consumed. Spending all permits above the
 *   warm-up threshold takes exactly the warm-up period. After an idle period the limiter cools down again.</li>
 * </ul>
 *
 * <p>Unlike Guava, waiting for a reservation is interruptible, and time is tracked in fractional nanoseconds so
 * that very small requests at very high rates are still accounted for. All methods are thread-safe.
 */
final class SmoothRateLimiter {

  private static final double NANOS_PER_SECOND = TimeUnit.SECONDS.toNanos(1);
  private static final double COLD_FACTOR = 3.0;

  private final LongSupplier ticker;
  private final long origin;
  private final double warmupNanos;

  private double stableIntervalNanos;
  private double maxPermits;
  private double storedPermits;
  private double thresholdPermits;
  private double slope;
  private double nextFreeNanos;

  SmoothRateLimiter(double permitsPerSecond, long warmupPeriod, TimeUnit unit) {
    this(permitsPerSecond, unit.toNanos(warmupPeriod), System::nanoTime);
  }

  SmoothRateLimiter(double permitsPerSecond, long warmupNanos, LongSupplier ticker) {
    if (warmupNanos < 0) {
      throw new IllegalArgumentException("warmup period must be non-negative, got: " + warmupNanos);
    }
    this.ticker = ticker;
    this.origin = ticker.getAsLong();
    this.warmupNanos = warmupNanos;
    setRate(permitsPerSecond);
  }

  synchronized void setRate(double permitsPerSecond) {
    if (!(permitsPerSecond > 0) || Double.isInfinite(permitsPerSecond)) {
      throw new IllegalArgumentException("permitsPerSecond must be positive and finite, got: " + permitsPerSecond);
    }
    resync(elapsedNanos());
    stableIntervalNanos = NANOS_PER_SECOND / permitsPerSecond;
    double oldMaxPermits = maxPermits;
    if (warmupNanos == 0) {
      maxPermits = permitsPerSecond;
      storedPermits = oldMaxPermits == 0 ? 0 : storedPermits * maxPermits / oldMaxPermits;
    } else {
      double coldIntervalNanos = stableIntervalNanos * COLD_FACTOR;
      thresholdPermits = 0.5 * warmupNanos / stableIntervalNanos;
      maxPermits = thresholdPermits + 2.0 * warmupNanos / (stableIntervalNanos + coldIntervalNanos);
      slope = (coldIntervalNanos - stableIntervalNanos) / (maxPermits - thresholdPermits);
      storedPermits = oldMaxPermits == 0 ? maxPermits : storedPermits * maxPermits / oldMaxPermits;
    }
  }

  synchronized double getRate() {
    return NANOS_PER_SECOND / stableIntervalNanos;
  }

  /**
   * Reserves the permits if they become available within the timeout, then waits until they are.
   *
   * @return true if the permits were acquired, false if they would not be available within the timeout
   * @throws InterruptedException if interrupted while waiting; the reservation is not given back
   */
  boolean tryAcquire(int permits, long timeout, TimeUnit unit) throws InterruptedException {
    long waitNanos = tryReserve(permits, unit.toNanos(timeout));
    if (waitNanos < 0) {
      return false;
    }
    if (waitNanos > 0) {
      TimeUnit.NANOSECONDS.sleep(waitNanos);
    }
    return true;
  }

  /**
   * Reserves the permits if they become available within the timeout.
   *
   * @return the nanoseconds to wait before the permits may be used, or -1 if nothing was reserved
   */
  synchronized long tryReserve(int permits, long timeoutNanos) {
    if (permits <= 0) {
      throw new IllegalArgumentException("permits must be positive, got: " + permits);
    }
    double now = elapsedNanos();
    if (nextFreeNanos > now + Math.max(0, timeoutNanos)) {
      return -1;
    }
    resync(now);
    double readyAt = nextFreeNanos;
    double fromStored = Math.min(permits, storedPermits);
    double fresh = permits - fromStored;
    nextFreeNanos += storedPermitsToWaitNanos(fromStored) + fresh * stableIntervalNanos;
    storedPermits -= fromStored;
    return (long) Math.ceil(Math.max(0, readyAt - now));
  }

  private void resync(double now) {
    if (now > nextFreeNanos) {
      double coolDownIntervalNanos = warmupNanos == 0 ? stableIntervalNanos : warmupNanos / maxPermits;
      storedPermits = Math.min(maxPermits, storedPermits + (now - nextFreeNanos) / coolDownIntervalNanos);
      nextFreeNanos = now;
    }
  }

  private double storedPermitsToWaitNanos(double permitsToTake) {
    if (warmupNanos == 0) {
      return 0;
    }
    double waitNanos = 0;
    double aboveThreshold = storedPermits - thresholdPermits;
    if (aboveThreshold > 0) {
      double taken = Math.min(aboveThreshold, permitsToTake);
      waitNanos = taken * (permitsToNanos(aboveThreshold) + permitsToNanos(aboveThreshold - taken)) / 2.0;
      permitsToTake -= taken;
    }
    return waitNanos + permitsToTake * stableIntervalNanos;
  }

  private double permitsToNanos(double permitsAboveThreshold) {
    return stableIntervalNanos + permitsAboveThreshold * slope;
  }

  private double elapsedNanos() {
    return ticker.getAsLong() - origin;
  }
}
