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

package org.apache.streampipes.processors.filters.jvm.processor;

import org.apache.streampipes.extensions.api.pe.IStreamPipesDataProcessor;
import org.apache.streampipes.extensions.api.pe.param.IDataProcessorParameters;
import org.apache.streampipes.extensions.api.pe.routing.SpOutputCollector;
import org.apache.streampipes.model.output.PropertyRenameRule;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.runtime.EventConverter;
import org.apache.streampipes.model.runtime.EventFactory;
import org.apache.streampipes.model.runtime.SchemaInfo;
import org.apache.streampipes.model.runtime.SourceInfo;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.processors.filters.jvm.processor.compose.ComposeProcessor;
import org.apache.streampipes.processors.filters.jvm.processor.enrich.MergeByEnrichProcessor;
import org.apache.streampipes.processors.filters.jvm.processor.merge.MergeByTimeProcessor;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MergeOutputBehaviorTest {

  static Stream<Arguments> merges() {
    return Stream.of(
        Arguments.of(new ComposeProcessor(), "s0", null, List.of("s1", "s0")),
        Arguments.of(new MergeByEnrichProcessor(), "s1", "Stream 1", List.of("s0", "s1")),
        Arguments.of(new MergeByEnrichProcessor(), "s0", "Stream 2", List.of("s1", "s0")),
        Arguments.of(new MergeByTimeProcessor(), "s1", null, List.of("s0", "s1"))
    );
  }

  @ParameterizedTest
  @MethodSource("merges")
  void keepsSelectedFieldsSchemaAndRenameOrder(IStreamPipesDataProcessor processor, String firstStream,
                                               String selectedStream, List<String> expectedOrder) {
    var params = mock(IDataProcessorParameters.class, RETURNS_DEEP_STUBS);
    var extractor = params.extractor();
    var outputSchema = new EventSchema();
    when(params.getModel().getOutputStream().getEventSchema()).thenReturn(outputSchema);
    when(extractor.outputKeySelectors()).thenReturn(List.of("s0::value", "s1::value"));

    if (selectedStream != null) {
      when(extractor.selectedSingleValue("select-stream", String.class)).thenReturn(selectedStream);
    }
    if (processor instanceof MergeByTimeProcessor) {
      when(extractor.mappingPropertyValue("timestamp_mapping_stream_1")).thenReturn("s0::timestamp");
      when(extractor.mappingPropertyValue("timestamp_mapping_stream_2")).thenReturn("s1::timestamp");
      when(extractor.singleValueParameter("time-interval", Integer.class)).thenReturn(10);
    }

    var collector = mock(SpOutputCollector.class);
    processor.onPipelineStarted(params, collector, null);

    var left = new PropertyRenameRule("s0::value", "leftValue");
    var right = new PropertyRenameRule("s1::value", "rightValue");
    Map<String, Event> events = Map.of("s0", event("s0", 20L, 3, left), "s1", event("s1", 21L, 7, right));
    processor.onEvent(events.get(firstStream), collector);
    verifyNoInteractions(collector);
    processor.onEvent(events.get("s0".equals(firstStream) ? "s1" : "s0"), collector);

    var captured = ArgumentCaptor.forClass(Event.class);
    verify(collector).collect(captured.capture());
    var output = captured.getValue();
    assertEquals(Map.of("leftValue", 3, "rightValue", 7), new EventConverter(output).toMap());
    assertSame(outputSchema, output.getSchemaInfo().getEventSchema());
    assertEquals(expectedOrder.stream().map(events::get)
            .map(event -> event.getSchemaInfo().getRenameRules().getFirst()).toList(),
        output.getSchemaInfo().getRenameRules());
    processor.onPipelineStopped();
  }

  private Event event(String stream, long timestamp, int value, PropertyRenameRule renameRule) {
    return EventFactory.fromMap(Map.of("timestamp", timestamp, "value", value, "extra", true),
        new SourceInfo(stream, stream), new SchemaInfo(new EventSchema(), List.of(renameRule)));
  }
}
