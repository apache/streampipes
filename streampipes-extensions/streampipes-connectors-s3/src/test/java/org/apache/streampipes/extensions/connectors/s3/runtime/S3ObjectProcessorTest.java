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

import org.apache.streampipes.commons.exceptions.connect.ParseException;
import org.apache.streampipes.extensions.api.connect.IParser;
import org.apache.streampipes.extensions.api.connect.IParserEventHandler;
import org.apache.streampipes.extensions.connectors.s3.route.PartialObjectException;
import org.apache.streampipes.model.connect.grounding.ParserDescription;
import org.apache.streampipes.model.connect.guess.SampleData;
import org.apache.streampipes.model.staticproperty.StaticProperty;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class S3ObjectProcessorTest {

  private final List<Map<String, Object>> collected = new ArrayList<>();
  private final S3ObjectProcessor processor =
      new S3ObjectProcessor(new LineParser(), collected::add);

  @Test
  void emitsEveryParsedEvent() throws Exception {
    processor.handle("input/a.txt", body("one", "two", "three"));

    assertEquals(
        List.of(Map.of("line", "one"), Map.of("line", "two"), Map.of("line", "three")),
        collected);
  }

  @Test
  void emptyObjectEmitsNoEvents() throws Exception {
    processor.handle("input/empty.txt", body());

    assertTrue(collected.isEmpty());
  }

  @Test
  void eventsOfSeveralObjectsAreAllEmitted() throws Exception {
    processor.handle("input/a.txt", body("one", "two"));
    processor.handle("input/b.txt", body("three"));

    assertEquals(3, collected.size());
  }

  @Test
  void parserFailureMidObjectReportsHowManyEventsWereAlreadyEmitted() {
    var error = assertThrows(
        PartialObjectException.class,
        () -> processor.handle("input/broken.txt", body("one", "two", LineParser.FAIL, "never")));

    assertEquals("input/broken.txt", error.objectKey());
    assertEquals(2, error.eventsEmitted());
    assertInstanceOf(ParseException.class, error.getCause());

    // The two events before the failure stay emitted.
    assertEquals(List.of(Map.of("line", "one"), Map.of("line", "two")), collected);
  }

  @Test
  void parserFailureBeforeAnyEventIsPassedOnUnwrapped() {
    // Nothing was emitted, so this is not a partial object and may be read again.
    assertThrows(
        ParseException.class,
        () -> processor.handle("input/broken.txt", body(LineParser.FAIL)));

    assertTrue(collected.isEmpty());
  }

  @Test
  void collectorFailureOnTheFirstEventIsPassedOnUnwrapped() {
    var collectorError = new IllegalStateException("collector down");
    var failingProcessor = new S3ObjectProcessor(new LineParser(), event -> {
      throw collectorError;
    });

    var error = assertThrows(
        IllegalStateException.class,
        () -> failingProcessor.handle("input/a.txt", body("one")));

    assertSame(collectorError, error);
  }

  @Test
  void collectorFailureAfterTheFirstEventIsWrappedAsPartialObject() {
    var collectorError = new IllegalStateException("collector down");
    var failingProcessor = new S3ObjectProcessor(new LineParser(), event -> {
      if (!collected.isEmpty()) {
        throw collectorError;
      }
      collected.add(event);
    });

    var error = assertThrows(
        PartialObjectException.class,
        () -> failingProcessor.handle("input/a.txt", body("one", "two")));

    assertSame(collectorError, error.getCause());
    assertEquals(1, error.eventsEmitted());
  }

  private static InputStream body(String... lines) {
    return new ByteArrayInputStream(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Minimal parser for the test: every non-empty line becomes one event {@code {"line": <text>}}.
   * A line equal to {@link #FAIL} makes parsing fail at that point.
   */
  private static final class LineParser implements IParser {

    static final String FAIL = "FAIL";

    @Override
    public ParserDescription declareDescription() {
      throw new UnsupportedOperationException();
    }

    @Override
    public SampleData getSampleData(InputStream inputStream) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void parse(InputStream inputStream, IParserEventHandler handler) throws ParseException {
      try (var reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          if (line.isEmpty()) {
            continue;
          }
          if (FAIL.equals(line)) {
            throw new ParseException("cannot parse line");
          }
          handler.handle(Map.of("line", line));
        }
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }

    @Override
    public IParser fromDescription(List<StaticProperty> configuration) {
      return this;
    }
  }
}