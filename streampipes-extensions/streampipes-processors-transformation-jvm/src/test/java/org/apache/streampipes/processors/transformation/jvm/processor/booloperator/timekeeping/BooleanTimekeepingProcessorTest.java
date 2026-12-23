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
package org.apache.streampipes.processors.transformation.jvm.processor.booloperator.timekeeping;

import org.apache.streampipes.processors.transformation.jvm.processor.datetime.DurationOutputUnit;
import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class BooleanTimekeepingProcessorTest {

  @Test
  void measuresOnlyOnRisingEdges() {
    TestConfiguration configuration = TestConfiguration.builder()
        .configWithDefaultPrefix(BooleanTimekeepingProcessor.LEFT_FIELD_ID, "start")
        .configWithDefaultPrefix(BooleanTimekeepingProcessor.RIGHT_FIELD_ID, "end")
        .config(BooleanTimekeepingProcessor.OUTPUT_UNIT_ID, DurationOutputUnit.MILLISECONDS)
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("start", false, "end", false),
        Map.of("start", true, "end", false),
        Map.of("start", true, "end", false),
        Map.of("start", true, "end", true),
        Map.of("start", true, "end", true),
        Map.of("start", false, "end", false),
        Map.of("start", true, "end", false),
        Map.of("start", false, "end", true)
    );

    List<Map<String, Object>> expectedEvents = List.of(
        Map.of("start", true, "end", true, "counter", 1L),
        Map.of("start", false, "end", true, "counter", 2L)
    );

    ProcessingElementTestExecutor testExecutor =
        new ProcessingElementTestExecutor(new BooleanTimekeepingProcessor(), configuration);

    testExecutor.run(inputEvents, expectedEvents);
  }
}
