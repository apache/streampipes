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
package org.apache.streampipes.processors.filters.jvm.processor.limit;

import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives;
import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RateLimitProcessorTest {

  @ParameterizedTest
  @ValueSource(strings = {"time-window", "length-window"})
  void requiresPositiveWindowSizes(String windowType) {
    var windows = new RateLimitProcessor().declareConfig().getDescription().getStaticProperties().stream()
        .filter(property -> property.getInternalName().equals("window-type"))
        .findFirst().orElseThrow().as(StaticPropertyAlternatives.class);
    var size = windows.getAlternatives().stream()
        .filter(option -> option.getInternalName().equals(windowType))
        .findFirst().orElseThrow().getStaticProperty().as(FreeTextStaticProperty.class);

    assertEquals(1.0, size.getMinValue());
    assertNull(size.getMaxValue());
    assertNull(size.getValueSpecification());
  }

  @Test
  void forwardsLastEventOfEachLengthWindow() {
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "False")
        .configWithDefaultPrefix("grouping-field", "randomnumber")
        .config("window-type", "length-window")
        .config("length-window-size", 5)
        .config("event-selection", "Last")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1623871490000L, "randomnumber", 62.0d),
        Map.of("timestamp", 1623871491000L, "randomnumber", 46.0d),
        Map.of("timestamp", 1623871492000L, "randomnumber", 41.0d),
        Map.of("timestamp", 1623871493000L, "randomnumber", 41.0d),
        Map.of("timestamp", 1623871494000L, "randomnumber", 22.0d),
        Map.of("timestamp", 1623871495000L, "randomnumber", 56.0d),
        Map.of("timestamp", 1623871496000L, "randomnumber", 95.0d),
        Map.of("timestamp", 1623871497000L, "randomnumber", 77.0d),
        Map.of("timestamp", 1623871498000L, "randomnumber", 85.0d),
        Map.of("timestamp", 1623871499000L, "randomnumber", 26.0d),
        Map.of("timestamp", 1623871500000L, "randomnumber", 21.0d)
    );

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 1623871494000L, "randomnumber", 22.0d),
        Map.of("timestamp", 1623871499000L, "randomnumber", 26.0d)
    );

    ProcessingElementTestExecutor testExecutor =
        new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration);

    testExecutor.run(inputEvents, expectedEvents);
  }

  @Test
  void forwardsFirstEventOfEachLengthWindow() {
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "False")
        .configWithDefaultPrefix("grouping-field", "randomnumber")
        .config("window-type", "length-window")
        .config("length-window-size", 3)
        .config("event-selection", "First")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1L, "randomnumber", 10.0d),
        Map.of("timestamp", 2L, "randomnumber", 11.0d),
        Map.of("timestamp", 3L, "randomnumber", 12.0d),
        Map.of("timestamp", 4L, "randomnumber", 13.0d),
        Map.of("timestamp", 5L, "randomnumber", 14.0d),
        Map.of("timestamp", 6L, "randomnumber", 15.0d)
    );

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 1L, "randomnumber", 10.0d),
        Map.of("timestamp", 4L, "randomnumber", 13.0d)
    );

    new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  @Test
  void forwardsAllEventsOfEachCompleteLengthWindow() {
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "False")
        .configWithDefaultPrefix("grouping-field", "randomnumber")
        .config("window-type", "length-window")
        .config("length-window-size", 5)
        .config("event-selection", "All")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1L, "randomnumber", 10.0d),
        Map.of("timestamp", 2L, "randomnumber", 11.0d),
        Map.of("timestamp", 3L, "randomnumber", 12.0d),
        Map.of("timestamp", 4L, "randomnumber", 13.0d),
        Map.of("timestamp", 5L, "randomnumber", 14.0d),
        Map.of("timestamp", 6L, "randomnumber", 15.0d)
    );

    ProcessingElementTestExecutor testExecutor =
        new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration);

    testExecutor.run(inputEvents, inputEvents.subList(0, 5));
  }

  @Test
  void forwardsFirstEventOfEachLengthWindowPerGroupWithInterleavedGroups() {
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "True")
        .configWithDefaultPrefix("grouping-field", "device")
        .config("window-type", "length-window")
        .config("length-window-size", 3)
        .config("event-selection", "First")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1L, "device", "A"),
        Map.of("timestamp", 2L, "device", "B"),
        Map.of("timestamp", 3L, "device", "A"),
        Map.of("timestamp", 4L, "device", "B"),
        Map.of("timestamp", 5L, "device", "A"),
        Map.of("timestamp", 6L, "device", "B"),
        Map.of("timestamp", 7L, "device", "A"),
        Map.of("timestamp", 8L, "device", "B"),
        Map.of("timestamp", 9L, "device", "A"),
        Map.of("timestamp", 10L, "device", "B")
    );

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 1L, "device", "A"),
        Map.of("timestamp", 2L, "device", "B"),
        Map.of("timestamp", 7L, "device", "A"),
        Map.of("timestamp", 8L, "device", "B")
    );

    new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  @Test
  void forwardsLastEventOfEachLengthWindowPerGroupWithInterleavedGroups() {
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "True")
        .configWithDefaultPrefix("grouping-field", "device")
        .config("window-type", "length-window")
        .config("length-window-size", 3)
        .config("event-selection", "Last")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1L, "device", "A"),
        Map.of("timestamp", 2L, "device", "B"),
        Map.of("timestamp", 3L, "device", "A"),
        Map.of("timestamp", 4L, "device", "B"),
        Map.of("timestamp", 5L, "device", "A"),
        Map.of("timestamp", 6L, "device", "B"),
        Map.of("timestamp", 7L, "device", "A"),
        Map.of("timestamp", 8L, "device", "B")
    );

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 5L, "device", "A"),
        Map.of("timestamp", 6L, "device", "B")
    );

    new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  // Regression tests for windows larger than the Integer cache (127):
  // guards against reference comparison on boxed counters.
  @Test
  void forwardsFirstEventOfLargeLengthWindow() {
    int windowSize = 200;
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "False")
        .configWithDefaultPrefix("grouping-field", "randomnumber")
        .config("window-type", "length-window")
        .config("length-window-size", windowSize)
        .config("event-selection", "First")
        .build();

    List<Map<String, Object>> inputEvents = new ArrayList<>();
    for (int i = 1; i <= windowSize + 1; i++) {
      inputEvents.add(Map.of("timestamp", (long) i, "randomnumber", (double) i));
    }

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 1L, "randomnumber", 1.0d),
        Map.of("timestamp", 201L, "randomnumber", 201.0d)
    );

    new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  @Test
  void forwardsLastEventOfLargeLengthWindow() {
    int windowSize = 200;
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "False")
        .configWithDefaultPrefix("grouping-field", "randomnumber")
        .config("window-type", "length-window")
        .config("length-window-size", windowSize)
        .config("event-selection", "Last")
        .build();

    List<Map<String, Object>> inputEvents = new ArrayList<>();
    for (int i = 1; i <= windowSize; i++) {
      inputEvents.add(Map.of("timestamp", (long) i, "randomnumber", (double) i));
    }

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 200L, "randomnumber", 200.0d)
    );

    new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void skipsNullEventsBeforeCountingOrGrouping(boolean groupingEnabled) {
    var configuration = TestConfiguration.builder()
        .config("grouping-enabled", groupingEnabled ? "True" : "False")
        .configWithDefaultPrefix("grouping-field", "device")
        .config("window-type", "length-window")
        .config("length-window-size", 2)
        .config("event-selection", "Last")
        .build();
    var processor = new RateLimitProcessor() {
      @Override
      public void onEvent(Event event, SpOutputCollector collector) {
        super.onEvent(null, collector);
        super.onEvent(event, collector);
      }
    };
    List<Map<String, Object>> events = List.of(
        Map.of("timestamp", 1L, "device", "A"),
        Map.of("timestamp", 2L, "device", "A")
    );
    new ProcessingElementTestExecutor(processor, configuration).run(events, List.of(events.get(1)));
  }

  @Test
  void forwardsFirstEventOfLengthWindowOfSizeOne() {
    assertEventOfLengthWindowOfSizeOne("First");
  }

  @Test
  void forwardsLastEventOfLengthWindowOfSizeOne() {
    assertEventOfLengthWindowOfSizeOne("Last");
  }

  @Test
  void forwardsAllEventsOfLengthWindowOfSizeOne() {
    assertEventOfLengthWindowOfSizeOne("All");
  }

  private void assertEventOfLengthWindowOfSizeOne(String eventSelection) {
    TestConfiguration configuration = TestConfiguration.builder()
        .config("grouping-enabled", "False")
        .configWithDefaultPrefix("grouping-field", "randomnumber")
        .config("window-type", "length-window")
        .config("length-window-size", 1)
        .config("event-selection", eventSelection)
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1L, "randomnumber", 10.0d),
        Map.of("timestamp", 2L, "randomnumber", 11.0d),
        Map.of("timestamp", 3L, "randomnumber", 12.0d),
        Map.of("timestamp", 4L, "randomnumber", 13.0d),
        Map.of("timestamp", 5L, "randomnumber", 14.0d),
        Map.of("timestamp", 6L, "randomnumber", 15.0d)
    );

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("timestamp", 1L, "randomnumber", 10.0d),
        Map.of("timestamp", 2L, "randomnumber", 11.0d),
        Map.of("timestamp", 3L, "randomnumber", 12.0d),
        Map.of("timestamp", 4L, "randomnumber", 13.0d),
        Map.of("timestamp", 5L, "randomnumber", 14.0d),
        Map.of("timestamp", 6L, "randomnumber", 15.0d)
    );

    new ProcessingElementTestExecutor(new RateLimitProcessor(), configuration)
        .run(inputEvents, expectedEvents);
  }
}
