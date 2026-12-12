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

package org.apache.streampipes.processors.transformation.jvm.processor.booloperator;

import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.processors.transformation.jvm.processor.booloperator.counter.BooleanCounterProcessor;
import org.apache.streampipes.processors.transformation.jvm.processor.booloperator.edge.SignalEdgeFilterProcessor;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BooleanEdgeParityTest {

  @ParameterizedTest
  @MethodSource("transitions")
  void keepsCounterAndFilterTransitions(String option, List<Integer> counterIndices, List<Integer> filterIndices) {
    var counter = new BooleanCounterProcessor();
    var counterParameters = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    when(counterParameters.extractor().mappingPropertyValue(BooleanCounterProcessor.FIELD_ID)).thenReturn("signal");
    when(counterParameters.extractor().selectedSingleValue(BooleanCounterProcessor.FLANK_ID, String.class))
        .thenReturn(option);
    var counterOutput = mock(SpOutputCollector.class);
    counter.onPipelineStarted(counterParameters, counterOutput, null);

    var filter = new SignalEdgeFilterProcessor();
    var filterOutput = mock(SpOutputCollector.class);
    filter.onPipelineStarted(filterParameters(option, 0, "Last"), filterOutput, null);

    List<Event> counterInputs = events(false, true, true, false, true, false);
    List<Event> filterInputs = events(false, true, true, false, true, false);
    counterInputs.forEach(event -> counter.onEvent(event, counterOutput));
    filterInputs.forEach(event -> filter.onEvent(event, filterOutput));

    List<Event> counted = collected(counterOutput, counterIndices.size());
    assertIndices(counterIndices, counted);
    assertEquals(IntStream.rangeClosed(1, counterIndices.size()).boxed().toList(),
        counted.stream().map(event -> event.getFieldByRuntimeName("counter").getAsPrimitive().getAsInt()).toList());
    assertIndices(filterIndices, collected(filterOutput, filterIndices.size()));
  }

  private static Stream<Arguments> transitions() {
    return Stream.of(
        Arguments.of("BOTH", List.of(1, 3, 4, 5), List.of(1, 3, 4, 5)),
        Arguments.of("FALSE -> TRUE", List.of(1, 4), List.of(1, 4)),
        Arguments.of("TRUE -> FALSE", List.of(0, 3, 5), List.of(3, 5)),
        Arguments.of("legacy", List.of(1, 3, 4, 5), List.of())
    );
  }

  @ParameterizedTest
  @MethodSource("bufferSelections")
  void keepsDelayedFilterSelection(String selection, List<Integer> expected) {
    var processor = new SignalEdgeFilterProcessor();
    var output = mock(SpOutputCollector.class);
    processor.onPipelineStarted(filterParameters("FALSE -> TRUE", 1, selection), output, null);
    events(false, true, true, true, false, true, true).forEach(event -> processor.onEvent(event, output));
    assertIndices(expected, collected(output, expected.size()));
  }

  private static Stream<Arguments> bufferSelections() {
    return Stream.of(
        Arguments.of("First", List.of(1, 5)),
        Arguments.of("Last", List.of(2, 6)),
        Arguments.of("All", List.of(1, 2, 5, 6))
    );
  }

  private IDataProcessorParameters filterParameters(String option, int delay, String selection) {
    var parameters = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    var extractor = parameters.extractor();
    when(extractor.mappingPropertyValue(SignalEdgeFilterProcessor.BOOLEAN_SIGNAL_FIELD)).thenReturn("signal");
    when(extractor.selectedSingleValue(SignalEdgeFilterProcessor.FLANK_ID, String.class)).thenReturn(option);
    when(extractor.singleValueParameter(SignalEdgeFilterProcessor.DELAY_ID, Integer.class)).thenReturn(delay);
    when(extractor.selectedSingleValue("event-selection-id", String.class)).thenReturn(selection);
    return parameters;
  }

  private List<Event> events(boolean... values) {
    return IntStream.range(0, values.length).mapToObj(index -> {
      var event = new Event();
      event.addField("index", index);
      event.addField("signal", values[index]);
      return event;
    }).toList();
  }

  private List<Event> collected(SpOutputCollector collector, int count) {
    var events = ArgumentCaptor.forClass(Event.class);
    verify(collector, times(count)).collect(events.capture());
    return events.getAllValues();
  }

  private void assertIndices(List<Integer> expected, List<Event> events) {
    assertEquals(expected,
        events.stream().map(event -> event.getFieldByRuntimeName("index").getAsPrimitive().getAsInt()).toList());
  }
}
