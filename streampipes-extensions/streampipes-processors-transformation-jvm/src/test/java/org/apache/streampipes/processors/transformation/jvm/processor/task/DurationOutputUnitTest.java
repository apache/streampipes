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

package org.apache.streampipes.processors.transformation.jvm.processor.task;

import org.apache.streampipes.extensions.api.pe.IStreamPipesDataProcessor;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.staticproperty.OneOfStaticProperty;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.processors.transformation.jvm.processor.booloperator.timekeeping.BooleanTimekeepingProcessor;
import org.apache.streampipes.processors.transformation.jvm.processor.booloperator.timer.BooleanTimerProcessor;
import org.apache.streampipes.processors.transformation.jvm.processor.stringoperator.timer.StringTimerProcessor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DurationOutputUnitTest {

  @Test
  void timeProcessorsKeepTheirExistingUnitOptions() {
    List<IStreamPipesDataProcessor> processors = List.of(
        new BooleanTimerProcessor(), new BooleanTimekeepingProcessor(),
        new StringTimerProcessor(), new TaskDurationProcessor());
    for (var processor : processors) {
      var units = processor.declareConfig().getDescription().getStaticProperties().stream()
          .filter(property -> "outputUnit".equals(property.getInternalName()))
          .map(OneOfStaticProperty.class::cast)
          .findFirst()
          .orElseThrow();
      assertEquals(List.of("Milliseconds", "Seconds", "Minutes"),
          units.getOptions().stream().map(Option::getName).toList());
    }
  }

  @ParameterizedTest
  @CsvSource({"Milliseconds,150000.0", "Seconds,150.0", "Minutes,2.5", "legacy,150000.0"})
  void taskDurationKeepsItsConversionAndUnknownUnitFallback(String unit, double expected) {
    var processor = new TaskDurationProcessor();
    var parameters = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    var extractor = parameters.extractor();
    when(extractor.mappingPropertyValue("task-field")).thenReturn("task");
    when(extractor.mappingPropertyValue("timestamp-field")).thenReturn("timestamp");
    when(extractor.selectedSingleValue("outputUnit", String.class)).thenReturn(unit);
    var collector = mock(SpOutputCollector.class);
    processor.onPipelineStarted(parameters, collector, null);

    processor.onEvent(taskEvent("first", 1_000L), collector);
    processor.onEvent(taskEvent("second", 151_000L), collector);

    var output = ArgumentCaptor.forClass(Event.class);
    verify(collector).collect(output.capture());
    var event = output.getValue();
    assertEquals("first-second", event.getFieldByRuntimeName("processId").getAsPrimitive().getAsString());
    assertEquals(expected, event.getFieldByRuntimeName("duration").getAsPrimitive().getAsDouble());
  }

  @Test
  void processorsRetainTheirOwnMissingUnitBehavior() {
    var parameters = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    when(parameters.extractor().selectedSingleValue(BooleanTimerProcessor.TIMER_FIELD_ID, String.class))
        .thenReturn("TRUE");

    assertDoesNotThrow(() -> new StringTimerProcessor().onPipelineStarted(parameters, null, null));
    assertThrows(NullPointerException.class,
        () -> new BooleanTimerProcessor().onPipelineStarted(parameters, null, null));
    assertThrows(NullPointerException.class,
        () -> new BooleanTimekeepingProcessor().onPipelineStarted(parameters, null, null));
    assertThrows(NullPointerException.class,
        () -> new TaskDurationProcessor().onPipelineStarted(parameters, null, null));
  }

  private Event taskEvent(String task, long timestamp) {
    var event = new Event();
    event.addField("task", task);
    event.addField("timestamp", timestamp);
    return event;
  }
}
