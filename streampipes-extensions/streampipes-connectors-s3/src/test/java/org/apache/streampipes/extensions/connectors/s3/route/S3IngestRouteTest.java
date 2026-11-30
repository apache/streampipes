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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class S3IngestRouteTest {

  private static final String KEY = "data/2026/events.json";

  @Test
  void idempotencyKeyStripsQuotesFromEtag() {
    // S3 returns the ETag wrapped in double quotes.
    assertEquals(KEY + "|9b2cf535f27731c974343645a3985328",
        S3IngestRoute.idempotencyKey(KEY, "\"9b2cf535f27731c974343645a3985328\""));
  }

  @Test
  void idempotencyKeyKeepsUnquotedEtag() {
    assertEquals(KEY + "|abc", S3IngestRoute.idempotencyKey(KEY, "abc"));
  }

  @Test
  void idempotencyKeyKeepsMultipartEtagSuffix() {
    assertEquals(KEY + "|abc-3", S3IngestRoute.idempotencyKey(KEY, "\"abc-3\""));
  }

  @Test
  void idempotencyKeyToleratesMissingEtag() {
    assertEquals(KEY + "|", S3IngestRoute.idempotencyKey(KEY, null));
  }

  @Test
  void quotedAndUnquotedEtagGiveTheSameKey() {
    assertEquals(
        S3IngestRoute.idempotencyKey(KEY, "\"abc\""),
        S3IngestRoute.idempotencyKey(KEY, "abc"));
  }

  @Test
  void overwrittenObjectGetsANewKey() {
    // Uploading new content under the same key changes the ETag, so the object is read again.
    assertNotEquals(
        S3IngestRoute.idempotencyKey(KEY, "\"etag-v1\""),
        S3IngestRoute.idempotencyKey(KEY, "\"etag-v2\""));
  }

  @Test
  void sameEtagUnderDifferentKeysGivesDifferentKeys() {
    // Identical content under two keys gives identical ETags; both objects must still be read.
    assertNotEquals(
        S3IngestRoute.idempotencyKey("a.json", "\"same\""),
        S3IngestRoute.idempotencyKey("b.json", "\"same\""));
  }
}