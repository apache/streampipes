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
package org.apache.streampipes.integration.adapters;

import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.connect.context.IAdapterGuessSchemaContext;
import org.apache.streampipes.extensions.api.connect.context.IAdapterRuntimeContext;
import org.apache.streampipes.extensions.api.extractor.IAdapterParameterExtractor;
import org.apache.streampipes.integration.containers.LocalStackS3Container;
import org.apache.streampipes.model.connect.guess.SampleData;
import org.apache.streampipes.sdk.extractor.AdapterParameterExtractor;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * S3-specific adapter behaviour, tested against one shared LocalStack container.
 * Each test uses its own bucket(s), so the tests do not influence each other.
 */
@Timeout(value = 5, unit = TimeUnit.MINUTES)
public class S3AdapterBehaviourIntegrationTest {

  private static final String PREFIX = "input/";
  private static final Duration TIMEOUT = Duration.ofSeconds(15);

  private static LocalStackS3Container s3Container;
  private static S3Client s3Client;

  private final IAdapterRuntimeContext runtimeContext = S3TestSupport.newRuntimeContext();
  private final List<String> bucketsToDelete = new ArrayList<>();
  private StreamPipesAdapter runningAdapter;

  @BeforeAll
  public static void startS3() {
    s3Container = S3TestSupport.newContainer();
    s3Container.start();
    s3Client = S3TestSupport.newS3Client(s3Container);
  }

  @AfterAll
  public static void stopS3() {
    if (s3Client != null) {
      s3Client.close();
    }
    if (s3Container != null) {
      s3Container.stop();
    }
  }

  @AfterEach
  public void cleanUp() throws AdapterException {
    try {
      if (runningAdapter != null) {
        runningAdapter.onAdapterStopped(null, runtimeContext);
        runningAdapter = null;
      }
    } finally {
      bucketsToDelete.forEach(bucket -> S3TestSupport.deleteBucket(s3Client, bucket));
      bucketsToDelete.clear();
    }
  }

  @Test
  public void deleteRemovesObjectAfterReadingIt() throws Exception {
    String bucket = createBucket("delete");
    String key = S3TestSupport.eventKey(PREFIX, 0);
    S3TestSupport.putJson(s3Client, bucket, key, testEvent(0));

    List<Map<String, Object>> events = start(extractor(bucket, S3TestSupport.DELETE, Map.of()));

    S3TestSupport.awaitUntil(() -> events.size() == 1, TIMEOUT, "The object's event was not emitted");
    assertEquals(testEvent(0), events.get(0));
    S3TestSupport.awaitUntil(
        () -> !S3TestSupport.objectExists(s3Client, bucket, key),
        TIMEOUT,
        "The object was not deleted after it was read");
  }

  @Test
  public void deleteLeavesObjectsOutsideThePatternAlone() throws Exception {
    String bucket = createBucket("delete-scope");
    // shares the listing prefix "input/" with the pattern "input/*", but a single star does not cross "/"
    String outsidePattern = PREFIX + "nested/event-000.json";
    String key = S3TestSupport.eventKey(PREFIX, 0);
    S3TestSupport.putJson(s3Client, bucket, outsidePattern, testEvent(99));
    S3TestSupport.putJson(s3Client, bucket, key, testEvent(0));

    List<Map<String, Object>> events = start(extractor(bucket, S3TestSupport.DELETE, Map.of()));

    S3TestSupport.awaitUntil(
        () -> !S3TestSupport.objectExists(s3Client, bucket, key),
        TIMEOUT,
        "The matching object was not deleted after it was read");
    // both objects come with the same poll; give the adapter time to get past the second one
    Thread.sleep(S3TestSupport.POLL_INTERVAL_MS * 4);
    assertEquals(List.of(testEvent(0)), List.copyOf(events));
    assertTrue(
        S3TestSupport.objectExists(s3Client, bucket, outsidePattern),
        "An object that does not match the pattern was deleted");
  }

  @Test
  public void deleteKeepsObjectThatCouldNotBeParsed() throws Exception {
    String bucket = createBucket("delete-broken");
    String brokenKey = PREFIX + "broken.json";
    String key = S3TestSupport.eventKey(PREFIX, 0);
    s3Client.putObject(b -> b.bucket(bucket).key(brokenKey), RequestBody.fromString("{ this is not json"));
    S3TestSupport.putJson(s3Client, bucket, key, testEvent(0));

    List<Map<String, Object>> events = start(extractor(bucket, S3TestSupport.DELETE, Map.of()));

    S3TestSupport.awaitUntil(
        () -> !S3TestSupport.objectExists(s3Client, bucket, key),
        TIMEOUT,
        "The readable object was not deleted after it was read");
    Thread.sleep(S3TestSupport.POLL_INTERVAL_MS * 4);
    assertEquals(List.of(testEvent(0)), List.copyOf(events));
    assertTrue(
        S3TestSupport.objectExists(s3Client, bucket, brokenKey),
        "An object that could not be ingested was deleted");
  }

  @Test
  public void moveTransfersObjectToArchiveBucket() throws Exception {
    String bucket = createBucket("move-src");
    String archiveBucket = createBucket("move-archive");
    String key = S3TestSupport.eventKey(PREFIX, 0);
    S3TestSupport.putJson(s3Client, bucket, key, testEvent(0));

    List<Map<String, Object>> events = start(extractor(
        bucket,
        S3TestSupport.MOVE,
        Map.of(S3TestSupport.ARCHIVE_BUCKET_KEY, archiveBucket)));

    S3TestSupport.awaitUntil(() -> events.size() == 1, TIMEOUT, "The object's event was not emitted");
    assertEquals(testEvent(0), events.get(0));
    S3TestSupport.awaitUntil(
        () -> !S3TestSupport.objectExists(s3Client, bucket, key),
        TIMEOUT,
        "The object was not removed from the source bucket");
    S3TestSupport.awaitUntil(
        () -> S3TestSupport.listKeys(s3Client, archiveBucket).stream().anyMatch(k -> k.endsWith("event-000.json")),
        TIMEOUT,
        "The object did not arrive in the archive bucket");
  }

  @Test
  public void keepInMemoryDoesNotEmitObjectTwice() throws Exception {
    String bucket = createBucket("keep");
    String firstKey = S3TestSupport.eventKey(PREFIX, 0);
    S3TestSupport.putJson(s3Client, bucket, firstKey, testEvent(0));

    List<Map<String, Object>> events = start(extractor(bucket, S3TestSupport.KEEP_IN_MEMORY, Map.of()));

    S3TestSupport.awaitUntil(() -> events.size() == 1, TIMEOUT, "The object's event was not emitted");

    // let the adapter poll several more times; the processed object must not be read again
    Thread.sleep(S3TestSupport.POLL_INTERVAL_MS * 6);
    assertEquals(1, events.size(), "The object was emitted again on a later poll");
    assertTrue(S3TestSupport.objectExists(s3Client, bucket, firstKey), "keep-in-memory must not remove the object");

    // a new object is still picked up, which shows that polling continued
    S3TestSupport.putJson(s3Client, bucket, S3TestSupport.eventKey(PREFIX, 1), testEvent(1));
    S3TestSupport.awaitUntil(() -> events.size() == 2, TIMEOUT, "A new object was not picked up");
    assertEquals(List.of(testEvent(0), testEvent(1)), List.copyOf(events));
  }

  @Test
  public void sampleDataReadsFirstMatchingObject() throws Exception {
    String bucket = createBucket("sample");
    // sorts before the prefix, so it would come first if the prefix were ignored
    S3TestSupport.putJson(s3Client, bucket, "aaa-outside-prefix/event-000.json", testEvent(99));
    S3TestSupport.putJson(s3Client, bucket, S3TestSupport.eventKey(PREFIX, 0), testEvent(0));
    S3TestSupport.putJson(s3Client, bucket, S3TestSupport.eventKey(PREFIX, 1), testEvent(1));

    SampleData sampleData = S3TestSupport.newAdapter().onSampleDataRequested(
        extractor(bucket, S3TestSupport.KEEP_IN_MEMORY, Map.of()),
        mock(IAdapterGuessSchemaContext.class));

    assertNotNull(sampleData.getSamples());
    assertFalse(sampleData.getSamples().isEmpty(), "No sample was returned");
    assertEquals(testEvent(0), sampleData.getSamples().get(0));
  }

  @Test
  public void missingBucketFailsWithAdapterException() {
    String missingBucket = S3TestSupport.uniqueBucketName("missing");
    IAdapterParameterExtractor extractor = extractor(missingBucket, S3TestSupport.KEEP_IN_MEMORY, Map.of());
    StreamPipesAdapter adapter = S3TestSupport.newAdapter();

    AdapterException exception = assertThrows(
        AdapterException.class,
        () -> adapter.onAdapterStarted(extractor, event -> { }, runtimeContext));

    assertNotNull(exception.getMessage());
    assertFalse(exception.getMessage().isBlank(), "The exception should explain what went wrong");
  }

  private String createBucket(String purpose) {
    String bucket = S3TestSupport.uniqueBucketName(purpose);
    s3Client.createBucket(b -> b.bucket(bucket));
    bucketsToDelete.add(bucket);
    return bucket;
  }

  private IAdapterParameterExtractor extractor(String bucket,
                                               String postProcessing,
                                               Map<String, Object> postProcessingOptions) {
    var configuration = S3TestSupport.newAdapter().declareConfig();
    var description = S3TestSupport.configure(
        configuration.getAdapterDescription(),
        s3Container,
        bucket,
        PREFIX,
        postProcessing,
        postProcessingOptions);
    return AdapterParameterExtractor.from(description, configuration.getSupportedParsers());
  }

  private List<Map<String, Object>> start(IAdapterParameterExtractor extractor) throws AdapterException {
    List<Map<String, Object>> events = new CopyOnWriteArrayList<>();
    runningAdapter = S3TestSupport.newAdapter();
    runningAdapter.onAdapterStarted(extractor, events::add, runtimeContext);
    return events;
  }

  private static Map<String, Object> testEvent(int index) {
    return Map.of("timestamp", index, "value", "test-data-" + index);
  }
}
