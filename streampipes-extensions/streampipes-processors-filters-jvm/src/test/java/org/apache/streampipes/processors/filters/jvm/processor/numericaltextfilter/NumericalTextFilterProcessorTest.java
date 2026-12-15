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

package org.apache.streampipes.processors.filters.jvm.processor.numericaltextfilter;

import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class NumericalTextFilterProcessorTest {

  @Test
  void matchesEventsWhenBothFiltersAreSatisfied() {
    var configuration = createConfiguration(">", 20.0d, "MATCHES", "active");

    List<Map<String, Object>> inputEvents = List.of(
        event("temperature", 25.5d, "status", "active", "timestamp", 1L),
        event("temperature", 25.5d, "status", "inactive", "timestamp", 2L),
        event("temperature", 15.0d, "status", "active", "timestamp", 3L)
    );

    List<Map<String, Object>> expectedEvents = List.of(
        event("temperature", 25.5d, "status", "active", "timestamp", 1L)
    );

    new ProcessingElementTestExecutor(new NumericalTextFilterProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  @Test
  void supportsContainsAndLessThanOrEqual() {
    var configuration = createConfiguration("<=", 50.0d, "CONTAINS", "warn");

    List<Map<String, Object>> inputEvents = List.of(
        event("temperature", 45.0d, "status", "warn: high vibration", "timestamp", 1L),
        event("temperature", 55.0d, "status", "warn: high vibration", "timestamp", 2L),
        event("temperature", 45.0d, "status", "normal", "timestamp", 3L)
    );

    List<Map<String, Object>> expectedEvents = List.of(
        event("temperature", 45.0d, "status", "warn: high vibration", "timestamp", 1L)
    );

    new ProcessingElementTestExecutor(new NumericalTextFilterProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  @Test
  void strictGreaterThanExcludesTheThreshold() {
    var configuration = createConfiguration(">", 20.0d, "MATCHES", "active");
    var aboveThreshold = event("temperature", 25.0d, "status", "active");
    var atThreshold = event("temperature", 20.0d, "status", "active");
    var wrongStatus = event("temperature", 25.0d, "status", "inactive");

    new ProcessingElementTestExecutor(new NumericalTextFilterProcessor(), configuration)
        .run(List.of(aboveThreshold, atThreshold, wrongStatus), List.of(aboveThreshold));
  }

  private TestConfiguration createConfiguration(
      String numberOperation,
      double numberValue,
      String textOperation,
      String keyword
  ) {
    return TestConfiguration.builder()
        .configWithDefaultPrefix("number-mapping", "temperature")
        .config("number-operation", numberOperation)
        .config("number-value", numberValue)
        .configWithDefaultPrefix("text-mapping", "status")
        .config("text-operation", textOperation)
        .config("text-keyword", keyword)
        .build();
  }

  private Map<String, Object> event(Object... keyValuePairs) {
    var event = new LinkedHashMap<String, Object>();
    for (int i = 0; i < keyValuePairs.length; i += 2) {
      event.put((String) keyValuePairs[i], keyValuePairs[i + 1]);
    }
    return event;
  }
}
