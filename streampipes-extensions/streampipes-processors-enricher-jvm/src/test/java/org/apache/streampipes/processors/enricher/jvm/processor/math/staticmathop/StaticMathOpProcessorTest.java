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
package org.apache.streampipes.processors.enricher.jvm.processor.math.staticmathop;

import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StaticMathOpProcessorTest {

  private StaticMathOpProcessor processor;

  @BeforeEach
  void setUp() {
    processor = new StaticMathOpProcessor();
  }

  @Test
  void staticmath1() {
    executeFixtureTest(
        "*",
        5.0d,
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 4.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 3.5d)
        ),
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 20.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 17.5d)
        )
    );
  }

  @Test
  void staticmath2() {
    executeFixtureTest(
        "/",
        1.5d,
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 6.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 3.0d)
        ),
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 4.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 2.0d)
        )
    );
  }

  @ParameterizedTest
  @CsvSource({"+, 4.0, 15.0", "-, 4.0, 7.0", "/, 4.0, 2.75", "*, 4.0, 44.0", "%, 4.0, 3.0",
      "/, 0.0, Infinity", "%, 0.0, NaN"})
  void appliesSelectedOperationInPlace(String operation, double rightOperand, double expected) {
    executeFixtureTest(operation, rightOperand,
        List.of(Map.of("temperature1", 11.0)), List.of(Map.of("temperature1", expected)));
  }

  @Test
  void unknownOperationDoesNotReplaceAnyPreviouslySelectedOperation() {
    var params = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    when(params.extractor().singleValueParameter("rightOperandValue", Double.class)).thenReturn(4.0);
    when(params.extractor().selectedSingleValue("operation", String.class)).thenReturn("legacy", "+", "legacy");

    processor.onPipelineStarted(params, null, null);
    assertNull(processor.arithmeticOperation);
    processor.onPipelineStarted(params, null, null);
    var selectedOperation = processor.arithmeticOperation;
    processor.onPipelineStarted(params, null, null);
    assertSame(selectedOperation, processor.arithmeticOperation);
  }

  private void executeFixtureTest(
      String operation,
      double rightOperand,
      List<Map<String, Object>> inputEvents,
      List<Map<String, Object>> outputEvents
  ) {
    TestConfiguration configuration = TestConfiguration.builder()
        .configWithDefaultPrefix("leftOperand", "temperature1")
        .config("rightOperandValue", rightOperand)
        .config("operation", operation)
        .build();

    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(processor, configuration);
    testExecutor.run(inputEvents, outputEvents);
  }
}
