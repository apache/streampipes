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

package org.apache.streampipes.extensions.connectors.s3.runtime;

import org.apache.streampipes.extensions.api.monitoring.IExtensionsLogger;
import org.apache.streampipes.extensions.connectors.s3.route.PartialObjectException;
import org.apache.streampipes.model.monitoring.SpLogMessage;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThrottledErrorReporterTest {

  private static final long INTERVAL_MS = 60_000;

  private final RecordingLogger logger = new RecordingLogger();
  private final AtomicLong now = new AtomicLong(1_000_000);
  private final ThrottledErrorReporter reporter =
      new ThrottledErrorReporter(logger, Duration.ofMillis(INTERVAL_MS), now::get);

  @Test
  void firstFailureIsReportedImmediately() {
    reporter.accept("input/a.json", new IllegalStateException("boom"));

    assertEquals(1, logger.errors.size());
    assertTrue(logger.errors.get(0).contains("input/a.json"));
    assertTrue(logger.errors.get(0).contains("boom"));
    assertFalse(logger.errors.get(0).contains("suppressed"));
  }

  @Test
  void identicalFailuresWithinTheIntervalAreSuppressed() {
    for (int i = 0; i < 5; i++) {
      reporter.accept("input/a.json", new IllegalStateException("boom"));
      now.addAndGet(1_000);
    }

    assertEquals(1, logger.errors.size());
  }

  @Test
  void nextReportAfterTheIntervalSaysHowManyWereSuppressed() {
    reporter.accept("input/a.json", new IllegalStateException("boom"));
    reporter.accept("input/a.json", new IllegalStateException("boom"));
    reporter.accept("input/a.json", new IllegalStateException("boom"));

    now.addAndGet(INTERVAL_MS);
    reporter.accept("input/a.json", new IllegalStateException("boom"));

    assertEquals(2, logger.errors.size());
    assertTrue(logger.errors.get(1).contains("2 further identical failure(s) suppressed"));
  }

  @Test
  void differentFailureIsReportedWithoutWaitingForTheInterval() {
    reporter.accept("input/a.json", new IllegalStateException("boom"));
    reporter.accept("input/a.json", new IllegalArgumentException("boom"));
    reporter.accept("input/b.json", new IllegalArgumentException("boom"));

    assertEquals(3, logger.errors.size());
  }

  @Test
  void sameFailureWithAChangingMessageIsStillSuppressed() {
    // Retries of one object fail with per-attempt details in the message.
    reporter.accept("input/a.json", new IllegalStateException("Event stream@1a8f"));
    reporter.accept("input/a.json", new IllegalStateException("Event stream@3ffe"));

    assertEquals(1, logger.errors.size());
  }

  @Test
  void failureWithoutObjectKeyIsReportedAsPollingError() {
    reporter.accept(null, new IllegalStateException("bucket unreachable"));

    assertTrue(logger.errors.get(0).contains("while polling"));
  }

  @Test
  void partialObjectIsReportedAsWarningWithTheEmittedEventCount() {
    reporter.accept("input/a.json",
        new PartialObjectException("input/a.json", 7, new IllegalStateException("broken record")));

    assertTrue(logger.errors.isEmpty());
    assertEquals(1, logger.warnings.size());
    assertTrue(logger.warnings.get(0).contains("input/a.json"));
    assertTrue(logger.warnings.get(0).contains("7 event(s)"));
  }

  private static final class RecordingLogger implements IExtensionsLogger {

    private final List<String> errors = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    @Override
    public void log(SpLogMessage logMessage) {
    }

    @Override
    public void error(Exception e) {
      errors.add(String.valueOf(e.getMessage()));
    }

    @Override
    public void error(String details, Exception e) {
      errors.add(details);
    }

    @Override
    public void info(String title, String details) {
    }

    @Override
    public void warn(String title, String details) {
      warnings.add(title + ": " + details);
    }
  }
}
