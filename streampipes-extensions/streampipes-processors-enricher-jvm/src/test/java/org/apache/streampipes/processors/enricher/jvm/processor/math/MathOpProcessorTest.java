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
package org.apache.streampipes.processors.enricher.jvm.processor.math;

import org.apache.streampipes.extensions.api.pe.IStreamPipesDataProcessor;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.model.staticproperty.OneOfStaticProperty;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.processors.enricher.jvm.processor.math.staticmathop.StaticMathOpProcessor;
import org.apache.streampipes.test.executors.ProcessingElementTestExecutor;
import org.apache.streampipes.test.executors.TestConfiguration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class MathOpProcessorTest{
  private MathOpProcessor processor;

  @BeforeEach
  public void setup(){
    processor = new MathOpProcessor();
  }

  @Test
  public void detectAdditionOperator(){
    TestConfiguration leftOperandConfiguration = TestConfiguration.builder()
            .configWithDefaultPrefix(MathOpProcessor.LEFT_OPERAND, "leftOperand")
            .configWithDefaultPrefix(MathOpProcessor.RIGHT_OPERAND, "rightOperand")
            .config(MathOpProcessor.OPERATION, "+").build();

    List<Map<String, Object>> inputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d));
    List<Map<String, Object>> outputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d, "calculationResult", 10.0d));
    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(
            processor, leftOperandConfiguration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  public void detectSubtractionOperator(){
    TestConfiguration leftOperandConfiguration = TestConfiguration.builder()
            .configWithDefaultPrefix(MathOpProcessor.LEFT_OPERAND, "leftOperand")
            .configWithDefaultPrefix(MathOpProcessor.RIGHT_OPERAND, "rightOperand")
            .config(MathOpProcessor.OPERATION, "-").build();

    List<Map<String, Object>> inputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d));
    List<Map<String, Object>> outputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d, "calculationResult", 0.0d));
    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(
            processor, leftOperandConfiguration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  public void detectMultiplicationOperator(){
    TestConfiguration leftOperandConfiguration = TestConfiguration.builder()
            .configWithDefaultPrefix(MathOpProcessor.LEFT_OPERAND, "leftOperand")
            .configWithDefaultPrefix(MathOpProcessor.RIGHT_OPERAND, "rightOperand")
            .config(MathOpProcessor.OPERATION, "*").build();

    List<Map<String, Object>> inputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d));
    List<Map<String, Object>> outputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d, "calculationResult", 25.0d));
    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(
            processor, leftOperandConfiguration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  public void detectDivisionOperator(){
    TestConfiguration leftOperandConfiguration = TestConfiguration.builder()
            .configWithDefaultPrefix(MathOpProcessor.LEFT_OPERAND, "leftOperand")
            .configWithDefaultPrefix(MathOpProcessor.RIGHT_OPERAND, "rightOperand")
            .config(MathOpProcessor.OPERATION, "/").build();

    List<Map<String, Object>> inputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d));
    List<Map<String, Object>> outputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d, "calculationResult", 1.0d));
    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(
            processor, leftOperandConfiguration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  public void detectModulusOperator(){
    TestConfiguration leftOperandConfiguration = TestConfiguration.builder()
            .configWithDefaultPrefix(MathOpProcessor.LEFT_OPERAND, "leftOperand")
            .configWithDefaultPrefix(MathOpProcessor.RIGHT_OPERAND, "rightOperand")
            .config(MathOpProcessor.OPERATION, "%").build();

    List<Map<String, Object>> inputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d));
    List<Map<String, Object>> outputEvents = List.of(
            Map.of("leftOperand", 5.0d, "rightOperand", 5.0d, "calculationResult", 0.0d));
    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(
            processor, leftOperandConfiguration);

    testExecutor.run(inputEvents, outputEvents);
  }

  @Test
  public void math1() {
    executeFixtureTest(
        "+",
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 2.0d, "temperature2", 3.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 3.0d, "temperature2", 4.0d)
        ),
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 2.0d, "temperature2", 3.0d, "calculationResult", 5.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 3.0d, "temperature2", 4.0d, "calculationResult", 7.0d)
        )
    );
  }

  @Test
  public void math2() {
    executeFixtureTest(
        "/",
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 4.0d, "temperature2", 4.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 100.0d, "temperature2", 5.0d)
        ),
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 4.0d, "temperature2", 4.0d, "calculationResult", 1.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 100.0d, "temperature2", 5.0d, "calculationResult", 20.0d)
        )
    );
  }

  @Test
  public void math3() {
    executeFixtureTest(
        "*",
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 4.0d, "temperature2", 2.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 3.5d, "temperature2", 5.0d)
        ),
        List.of(
            Map.of("timestamp", 1623871499055L, "temperature1", 4.0d, "temperature2", 2.0d, "calculationResult", 8.0d),
            Map.of("timestamp", 1623871500059L, "temperature1", 3.5d, "temperature2", 5.0d, "calculationResult", 17.5d)
        )
    );
  }

  @Test
  void bothProcessorsDeclareOperatorsInTheirExistingOrder() {
    List<IStreamPipesDataProcessor> processors = List.of(processor, new StaticMathOpProcessor());
    for (var configuredProcessor : processors) {
      var operations = configuredProcessor.declareConfig().getDescription().getStaticProperties().stream()
          .filter(property -> MathOpProcessor.OPERATION.equals(property.getInternalName()))
          .map(OneOfStaticProperty.class::cast)
          .findFirst()
          .orElseThrow();
      assertEquals(List.of("+", "-", "/", "*", "%"),
          operations.getOptions().stream().map(Option::getName).toList());
    }
  }

  @Test
  void unknownOperationFailsAtStartup() {
    var params = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    when(params.extractor().selectedSingleValue(MathOpProcessor.OPERATION, String.class)).thenReturn("legacy");

    var error = assertThrows(IllegalArgumentException.class, () -> processor.onPipelineStarted(params, null, null));
    assertEquals("Unsupported operation: legacy", error.getMessage());
  }

  @Test
  void neitherProcessorAcceptsMissingOperation() {
    var params = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    when(params.extractor().singleValueParameter("rightOperandValue", Double.class)).thenReturn(2.0);

    assertThrows(NullPointerException.class, () -> processor.onPipelineStarted(params, null, null));
    assertThrows(NullPointerException.class,
        () -> new StaticMathOpProcessor().onPipelineStarted(params, null, null));
  }

  private void executeFixtureTest(
      String operation,
      List<Map<String, Object>> inputEvents,
      List<Map<String, Object>> outputEvents
  ) {
    TestConfiguration configuration = TestConfiguration.builder()
        .configWithDefaultPrefix(MathOpProcessor.LEFT_OPERAND, "temperature1")
        .configWithDefaultPrefix(MathOpProcessor.RIGHT_OPERAND, "temperature2")
        .config(MathOpProcessor.OPERATION, operation)
        .build();

    ProcessingElementTestExecutor testExecutor = new ProcessingElementTestExecutor(processor, configuration);
    testExecutor.run(inputEvents, outputEvents);
  }
}
