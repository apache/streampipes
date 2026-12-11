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

package org.apache.streampipes.processors.filters.jvm.processor.numericalfilter;

import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

public class NumericalFilterProcessorTest {

  private static final String PROPERTY_NAME = "propertyName";
  private NumericalFilterProcessor processor;


  @BeforeEach
  public void setup() {
    processor = new NumericalFilterProcessor();
  }

  @Test
  public void testLowerThenOperatorFilterNotApplied() {

    TestConfiguration configuration = TestConfiguration.builder()
        .configWithDefaultPrefix(NumericalFilterProcessor.NUMBER_MAPPING, PROPERTY_NAME)
        .config(NumericalFilterProcessor.VALUE, 10.0)
        .config(NumericalFilterProcessor.OPERATION, "<")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of(PROPERTY_NAME, 1.0f)
    );

    List<Map<String, Object>> outputEvents = List.of(
        Map.of(PROPERTY_NAME, 1.0f)
    );

    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(processor, configuration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  public void testLowerThenOperatorFilterApplied() {

    TestConfiguration configuration = TestConfiguration.builder()
        .configWithDefaultPrefix(NumericalFilterProcessor.NUMBER_MAPPING, PROPERTY_NAME)
        .config(NumericalFilterProcessor.VALUE, 10.0)
        .config(NumericalFilterProcessor.OPERATION, "<")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of(PROPERTY_NAME, 11.0f)
    );

    List<Map<String, Object>> outputEvents = List.of();

    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(processor, configuration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  void equalityUsesAStrictTolerance() {
    var configuration = TestConfiguration.builder()
        .configWithDefaultPrefix(NumericalFilterProcessor.NUMBER_MAPPING, PROPERTY_NAME)
        .config(NumericalFilterProcessor.OPERATION, "==")
        .config(NumericalFilterProcessor.VALUE, 0.0)
        .build();
    var withinTolerance = Map.<String, Object>of(PROPERTY_NAME, 0.0000005);
    var atTolerance = Map.<String, Object>of(PROPERTY_NAME, 0.000001);
    var outsideTolerance = Map.<String, Object>of(PROPERTY_NAME, 0.000002);

    new ProcessingElementTestExecutor(processor, configuration)
        .run(List.of(withinTolerance, atTolerance, outsideTolerance), List.of(withinTolerance));
  }

  @Test
  public void numericalFilter1() {
    TestConfiguration configuration = TestConfiguration.builder()
        .configWithDefaultPrefix(NumericalFilterProcessor.NUMBER_MAPPING, "randomnumber")
        .config(NumericalFilterProcessor.VALUE, 50.0d)
        .config(NumericalFilterProcessor.OPERATION, ">")
        .build();

    List<Map<String, Object>> inputEvents = List.of(
        Map.of("timestamp", 1623871499055L, "randomnumber", 62.0d),
        Map.of("timestamp", 1623871500059L, "randomnumber", 46.0d),
        Map.of("timestamp", 1623871501064L, "randomnumber", 41.0d),
        Map.of("timestamp", 1623871502070L, "randomnumber", 41.0d),
        Map.of("timestamp", 1623871503078L, "randomnumber", 22.0d),
        Map.of("timestamp", 1623871504082L, "randomnumber", 56.0d),
        Map.of("timestamp", 1623871505084L, "randomnumber", 95.0d),
        Map.of("timestamp", 1623871506086L, "randomnumber", 77.0d),
        Map.of("timestamp", 1623871507091L, "randomnumber", 85.0d),
        Map.of("timestamp", 1623871508093L, "randomnumber", 22.0d)
    );

    List<Map<String, Object>> outputEvents = List.of(
        Map.of("timestamp", 1623871499055L, "randomnumber", 62.0d),
        Map.of("timestamp", 1623871504082L, "randomnumber", 56.0d),
        Map.of("timestamp", 1623871505084L, "randomnumber", 95.0d),
        Map.of("timestamp", 1623871506086L, "randomnumber", 77.0d),
        Map.of("timestamp", 1623871507091L, "randomnumber", 85.0d)
    );

    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(processor, configuration);
    testExecutor.run(inputEvents, outputEvents);
  }

}
