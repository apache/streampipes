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

import org.apache.camel.spi.IdempotentRepository;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Decides what happens to one polled object: whether it is read, and what becomes of it afterwards.
 *
 * <ul>
 *   <li>Objects outside the pattern, and objects that were seen before, are not touched.</li>
 *   <li>An object that was ingested completely gets the after-read action.</li>
 *   <li>An object that failed before any event was emitted is read again on a later poll, at most
 *   {@link #MAX_ATTEMPTS} times in total.</li>
 *   <li>An object whose events are (partly) downstream already is never read again, because that
 *   would duplicate them. It stays in the bucket.</li>
 * </ul>
 *
 * <p>Failures are reported, never thrown: one object must not stop the poll.</p>
 */
public class S3ObjectIngestor {

  static final int MAX_ATTEMPTS = 3;
  private static final int MAX_TRACKED_FAILURES = 1_000;

  private final ObjectKeyPattern pattern;
  private final AfterReadAction afterRead;
  private final S3ObjectStore objects;
  private final S3ObjectHandler handler;
  private final IdempotentRepository seen;
  private final BiConsumer<String, Exception> errorReporter;
  private final Map<String, Integer> failedAttempts = new LinkedHashMap<>() {
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
      return size() > MAX_TRACKED_FAILURES;
    }
  };

  public S3ObjectIngestor(
      S3IngestSettings settings,
      S3ObjectStore objects,
      S3ObjectHandler handler,
      IdempotentRepository seen,
      BiConsumer<String, Exception> errorReporter
  ) {
    this.pattern = settings.pattern();
    this.afterRead = settings.afterRead();
    this.objects = objects;
    this.handler = handler;
    this.seen = seen;
    this.errorReporter = errorReporter;
  }

  /**
   * Called once per object and poll. Only the poll thread calls it.
   */
  public void onObject(String objectKey, String etag) {
    if (!pattern.matches(objectKey)) {
      return;
    }
    var id = idempotencyKey(objectKey, etag);
    if (!seen.add(id)) {
      return;
    }

    try {
      read(objectKey);
    } catch (PartialObjectException e) {
      errorReporter.accept(objectKey, e);
      return;
    } catch (Exception e) {
      retryOrGiveUp(id, objectKey, e);
      return;
    }
    failedAttempts.remove(id);

    try {
      objects.afterRead(objectKey);
    } catch (Exception e) {
      errorReporter.accept(objectKey, SkippedObjectException.afterReadFailed(objectKey, afterRead, e));
      return;
    }
    if (!afterRead.isReadOnly()) {
      // The object left the bucket. Forget it, so that the same content uploaded again under the
      // same key is ingested again.
      seen.remove(id);
    }
  }

  private void read(String objectKey) throws Exception {
    var body = objects.open(objectKey);
    try {
      handler.handle(objectKey, body);
    } finally {
      closeQuietly(body);
    }
  }

  private void retryOrGiveUp(String id, String objectKey, Exception failure) {
    var attempts = failedAttempts.merge(id, 1, Integer::sum);
    if (attempts < MAX_ATTEMPTS) {
      // Nothing was emitted, so a later poll may read the object again.
      seen.remove(id);
      errorReporter.accept(objectKey, failure);
    } else {
      failedAttempts.remove(id);
      errorReporter.accept(objectKey, SkippedObjectException.attemptsExhausted(objectKey, attempts, failure));
    }
  }

  private static void closeQuietly(InputStream body) {
    try {
      body.close();
    } catch (IOException e) {
      // The object was read (or its failure is already on its way); a failed close changes nothing.
    }
  }

  static String idempotencyKey(String objectKey, String etag) {
    var cleanedEtag = etag == null ? "" : etag.replace("\"", "");
    return objectKey + "|" + cleanedEtag;
  }
}
