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

import org.apache.camel.CamelContext;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.model.RouteDefinition;
import org.apache.camel.spi.IdempotentRepository;
import org.apache.camel.support.processor.idempotent.FileIdempotentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Runs the route definition, fed through a direct endpoint instead of a polled bucket. What the
 * poll delivers for an object is its key and ETag as headers. The decisions per object are tested
 * in {@link S3ObjectIngestorTest}.
 */
class S3IngestRouteTest {

  private static final String KEY = "input/a.json";

  private final List<String> handled = new ArrayList<>();

  @Test
  void polledObjectReachesTheHandler(@TempDir Path dir) throws Exception {
    var context = start(dir.resolve("seen.txt"));
    try {
      poll(context, KEY, "\"etag-1\"");
    } finally {
      context.stop();
    }

    assertEquals(List.of(KEY), handled);
  }

  @Test
  void fileRepositoryRemembersObjectsAcrossRestarts(@TempDir Path dir) throws Exception {
    var storeFile = dir.resolve("seen.txt");

    var first = start(storeFile);
    try {
      poll(first, KEY, "\"etag-1\"");
    } finally {
      first.stop();
    }

    // A new context and a new repository on the same file, as after an adapter restart.
    var second = start(storeFile);
    try {
      poll(second, KEY, "\"etag-1\"");
      poll(second, "input/b.json", "\"etag-2\"");
    } finally {
      second.stop();
    }

    assertEquals(List.of(KEY, "input/b.json"), handled);
  }

  private CamelContext start(Path storeFile) throws Exception {
    var settings = new S3IngestSettings(
        new S3ConnectionSettings("http://localhost:9000", "us-east-1", "access", "secret", "bucket"),
        ObjectKeyPattern.compile("input/*.json"),
        AfterReadAction.KEEP_PERSISTENT,
        null,
        1_000L,
        10);
    IdempotentRepository repository = FileIdempotentRepository.fileIdempotentRepository(storeFile.toFile(), 100);

    var context = new DefaultCamelContext();
    context.addRoutes(new S3IngestRoute(
        settings, new EmptyObjects(), (key, body) -> handled.add(key), repository, (key, error) -> { }) {
      @Override
      protected RouteDefinition source() {
        return from("direct:poll");
      }
    });
    context.start();
    return context;
  }

  private static void poll(CamelContext context, String key, String etag) throws Exception {
    try (var template = context.createProducerTemplate()) {
      template.sendBodyAndHeaders("direct:poll", null, Map.of(
          S3IngestRoute.KEY_HEADER, key,
          S3IngestRoute.ETAG_HEADER, etag));
    }
  }

  private static final class EmptyObjects implements S3ObjectStore {

    @Override
    public InputStream open(String objectKey) {
      return new ByteArrayInputStream(new byte[0]);
    }

    @Override
    public void afterRead(String objectKey) {
    }
  }
}
