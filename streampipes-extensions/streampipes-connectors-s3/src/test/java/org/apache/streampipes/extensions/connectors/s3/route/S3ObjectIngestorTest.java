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

package org.apache.streampipes.extensions.connectors.s3.route;

import org.apache.streampipes.extensions.connectors.s3.client.S3ConnectionSettings;

import org.apache.camel.spi.IdempotentRepository;
import org.apache.camel.support.processor.idempotent.MemoryIdempotentRepository;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class S3ObjectIngestorTest {

  private static final String KEY = "input/a.json";
  private static final String ETAG = "\"etag-1\"";

  private final RecordingStore store = new RecordingStore();
  private final List<String> handled = new ArrayList<>();
  private final List<Exception> reported = new ArrayList<>();
  private final IdempotentRepository seen = MemoryIdempotentRepository.memoryIdempotentRepository(100);
  private S3ObjectHandler handler = (key, body) -> handled.add(key);

  @Test
  void matchingObjectIsIngestedAndThenDeleted() {
    var ingestor = ingestor(AfterReadAction.DELETE);

    ingestor.onObject(KEY, ETAG);

    assertEquals(List.of(KEY), handled);
    assertEquals(List.of(KEY), store.afterRead);
    assertTrue(reported.isEmpty());
  }

  @Test
  void objectOutsideThePatternIsNeitherReadNorDeleted() {
    var ingestor = ingestor(AfterReadAction.DELETE);

    // Both share the literal prefix "input/", so the poll does deliver them.
    ingestor.onObject("input/notes.txt", ETAG);
    ingestor.onObject("input/sub/a.json", ETAG);

    assertTrue(store.opened.isEmpty());
    assertTrue(store.afterRead.isEmpty());
  }

  @Test
  void keptObjectIsReadOnceUntilItsContentChanges() {
    var ingestor = ingestor(AfterReadAction.KEEP_IN_MEMORY);

    ingestor.onObject(KEY, ETAG);
    ingestor.onObject(KEY, ETAG);
    assertEquals(List.of(KEY), handled);

    ingestor.onObject(KEY, "\"etag-2\"");
    assertEquals(List.of(KEY, KEY), handled);
  }

  @Test
  void deletedObjectIsReadAgainWhenUploadedAgain() {
    var ingestor = ingestor(AfterReadAction.DELETE);

    ingestor.onObject(KEY, ETAG);
    ingestor.onObject(KEY, ETAG);

    assertEquals(List.of(KEY, KEY), handled);
    assertEquals(List.of(KEY, KEY), store.afterRead);
  }

  @Test
  void partiallyIngestedObjectIsNeitherDeletedNorReadAgain() {
    var partial = new PartialObjectException(KEY, 2, new IllegalStateException("broken record"));
    handler = (key, body) -> {
      handled.add(key);
      throw partial;
    };
    var ingestor = ingestor(AfterReadAction.DELETE);

    ingestor.onObject(KEY, ETAG);
    ingestor.onObject(KEY, ETAG);

    assertEquals(List.of(KEY), handled, "A second read would emit the first events twice");
    assertTrue(store.afterRead.isEmpty(), "The rest of the object would be lost");
    assertEquals(List.of(partial), reported);
  }

  @Test
  void objectThatFailedBeforeAnyEventIsLeftAloneAndReadAgainOnTheNextPoll() {
    var failure = new IllegalStateException("collector down");
    handler = (key, body) -> {
      handled.add(key);
      if (handled.size() == 1) {
        throw failure;
      }
    };
    var ingestor = ingestor(AfterReadAction.MOVE);

    ingestor.onObject(KEY, ETAG);
    assertTrue(store.afterRead.isEmpty());
    assertEquals(List.of(failure), reported);

    ingestor.onObject(KEY, ETAG);
    assertEquals(List.of(KEY, KEY), handled);
    assertEquals(List.of(KEY), store.afterRead);
  }

  @Test
  void objectThatCouldNotBeOpenedIsReadAgainOnTheNextPoll() {
    store.failNextOpen = new IOException("connection reset");
    var ingestor = ingestor(AfterReadAction.KEEP_IN_MEMORY);

    ingestor.onObject(KEY, ETAG);
    assertTrue(handled.isEmpty());
    assertEquals(1, reported.size());

    ingestor.onObject(KEY, ETAG);
    assertEquals(List.of(KEY), handled);
  }

  @Test
  void objectThatKeepsFailingIsSkippedAfterTheLastAttempt() {
    handler = (key, body) -> {
      handled.add(key);
      throw new IllegalStateException("not json");
    };
    var ingestor = ingestor(AfterReadAction.DELETE);

    for (int poll = 0; poll < S3ObjectIngestor.MAX_ATTEMPTS + 3; poll++) {
      ingestor.onObject(KEY, ETAG);
    }

    assertEquals(S3ObjectIngestor.MAX_ATTEMPTS, handled.size());
    assertEquals(S3ObjectIngestor.MAX_ATTEMPTS, reported.size());
    var last = assertInstanceOf(SkippedObjectException.class, reported.get(reported.size() - 1));
    assertTrue(last.getMessage().contains(KEY));
    assertTrue(last.getMessage().contains("not json"));
    assertTrue(store.afterRead.isEmpty());
  }

  @Test
  void attemptsOfAnObjectThatRecoveredAreNotHeldAgainstItsNextUpload() {
    var failing = new boolean[] {true};
    handler = (key, body) -> {
      handled.add(key);
      if (failing[0]) {
        throw new IllegalStateException("collector down");
      }
    };
    var ingestor = ingestor(AfterReadAction.DELETE);

    ingestor.onObject(KEY, ETAG);
    ingestor.onObject(KEY, ETAG);
    failing[0] = false;
    ingestor.onObject(KEY, ETAG);
    assertEquals(List.of(KEY), store.afterRead);

    // The same object arrives again and fails again: it gets the full number of attempts.
    failing[0] = true;
    handled.clear();
    for (int poll = 0; poll < S3ObjectIngestor.MAX_ATTEMPTS + 1; poll++) {
      ingestor.onObject(KEY, ETAG);
    }
    assertEquals(S3ObjectIngestor.MAX_ATTEMPTS, handled.size());
  }

  @Test
  void failedDeleteIsReportedAndTheObjectIsNotReadAgain() {
    store.failAfterRead = new IllegalStateException("access denied");
    var ingestor = ingestor(AfterReadAction.DELETE);

    ingestor.onObject(KEY, ETAG);
    ingestor.onObject(KEY, ETAG);

    assertEquals(List.of(KEY), handled, "A second read would emit every event twice");
    assertEquals(1, reported.size());
    var error = assertInstanceOf(SkippedObjectException.class, reported.get(0));
    assertSame(store.failAfterRead, error.getCause());
    assertTrue(error.getMessage().contains(KEY));
  }

  @Test
  void failedCloseAfterACompleteReadDoesNotCauseASecondRead() {
    store.failClose = true;
    var ingestor = ingestor(AfterReadAction.KEEP_IN_MEMORY);

    ingestor.onObject(KEY, ETAG);
    ingestor.onObject(KEY, ETAG);

    assertEquals(List.of(KEY), handled);
    assertEquals(1, store.closed);
    assertTrue(reported.isEmpty());
  }

  @Test
  void bodyIsClosedWhenReadingFails() {
    handler = (key, body) -> {
      throw new IllegalStateException("boom");
    };

    ingestor(AfterReadAction.KEEP_IN_MEMORY).onObject(KEY, ETAG);

    assertEquals(1, store.closed);
  }

  @Test
  void idempotencyKeyIgnoresTheQuotesS3PutsAroundAnEtag() {
    assertEquals(KEY + "|abc", S3ObjectIngestor.idempotencyKey(KEY, "\"abc\""));
    assertEquals(KEY + "|abc", S3ObjectIngestor.idempotencyKey(KEY, "abc"));
    assertEquals(KEY + "|abc-3", S3ObjectIngestor.idempotencyKey(KEY, "\"abc-3\""));
  }

  @Test
  void idempotencyKeyToleratesMissingEtag() {
    assertEquals(KEY + "|", S3ObjectIngestor.idempotencyKey(KEY, null));
  }

  @Test
  void idempotencyKeyDiffersByKeyAndByContent() {
    assertNotEquals(
        S3ObjectIngestor.idempotencyKey(KEY, "\"etag-v1\""),
        S3ObjectIngestor.idempotencyKey(KEY, "\"etag-v2\""));
    assertNotEquals(
        S3ObjectIngestor.idempotencyKey("a.json", "\"same\""),
        S3ObjectIngestor.idempotencyKey("b.json", "\"same\""));
  }

  private S3ObjectIngestor ingestor(AfterReadAction action) {
    var settings = new S3IngestSettings(
        new S3ConnectionSettings("http://localhost:9000", "us-east-1", "access", "secret", "bucket"),
        ObjectKeyPattern.compile("input/*.json"),
        action,
        action == AfterReadAction.MOVE ? "archive" : null,
        1_000L,
        10);
    return new S3ObjectIngestor(
        settings, store, (key, body) -> handler.handle(key, body), seen, (key, error) -> reported.add(error));
  }

  private static final class RecordingStore implements S3ObjectStore {

    private final List<String> opened = new ArrayList<>();
    private final List<String> afterRead = new ArrayList<>();
    private int closed;
    private boolean failClose;
    private Exception failNextOpen;
    private Exception failAfterRead;

    @Override
    public InputStream open(String objectKey) throws Exception {
      if (failNextOpen != null) {
        var failure = failNextOpen;
        failNextOpen = null;
        throw failure;
      }
      opened.add(objectKey);
      return new ByteArrayInputStream(new byte[0]) {
        @Override
        public void close() throws IOException {
          closed++;
          if (failClose) {
            throw new IOException("connection already closed");
          }
        }
      };
    }

    @Override
    public void afterRead(String objectKey) throws Exception {
      if (failAfterRead != null) {
        throw failAfterRead;
      }
      afterRead.add(objectKey);
    }
  }
}
