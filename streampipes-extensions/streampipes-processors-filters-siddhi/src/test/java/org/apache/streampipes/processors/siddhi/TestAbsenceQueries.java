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

package org.apache.streampipes.processors.siddhi;

import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.processors.siddhi.sequence.SequenceSiddhiProcessor;
import org.apache.streampipes.processors.siddhi.stop.StreamStopSiddhiProcessor;
import org.apache.streampipes.test.generator.InvocationGraphGenerator;
import org.apache.streampipes.wrapper.params.generator.DataProcessorParameterGenerator;
import org.apache.streampipes.wrapper.siddhi.SiddhiAppConfig;
import org.apache.streampipes.wrapper.siddhi.engine.StreamPipesSiddhiProcessor;
import org.apache.streampipes.wrapper.siddhi.model.SiddhiProcessorParams;
import org.apache.streampipes.wrapper.siddhi.output.SiddhiFirstOutputConfig;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestAbsenceQueries {

  @ParameterizedTest
  @ValueSource(ints = {7, 42})
  void sequenceKeepsTheFirstInputAndWildcardProjection(int duration) {
    var config = statements(new SequenceSiddhiProcessor(), duration, List.of("Primary", "Secondary"));
    assertQuery(config, """
        from every not Primary for %d sec
        select *
        insert into Result;""".formatted(duration));
  }

  @ParameterizedTest
  @ValueSource(ints = {7, 42})
  void streamStopKeepsItsDeclarationAndAlertProjection(int duration) {
    var config = statements(new StreamStopSiddhiProcessor(), duration, List.of("Primary"));
    assertQuery(config, """
        define stream Test(timestamp LONG,message STRING);
        from every not Primary for %d sec
        select currentTimeMillis() as timestamp, 'Event stream has stopped' as message
        insert into Result;""".formatted(duration));
  }

  private SiddhiAppConfig statements(StreamPipesSiddhiProcessor processor, int duration,
                                    List<String> inputStreams) {
    var invocation = InvocationGraphGenerator.makeEmptyInvocation(processor.declareModel());
    var durationProperty = (FreeTextStaticProperty) invocation.getStaticProperties().getFirst();
    assertEquals("duration", durationProperty.getInternalName());
    durationProperty.setValue(Integer.toString(duration));
    var parameters = new DataProcessorParameterGenerator().makeParameters(invocation);
    var siddhiParams = new SiddhiProcessorParams(parameters, inputStreams, Map.of(), List.of(), List.of());
    return processor.makeStatements(siddhiParams, "Result");
  }

  private void assertQuery(SiddhiAppConfig config, String query) {
    assertEquals(List.of(query), config.getQueries());
    assertTrue(config.getDefinitions().isEmpty());
    assertInstanceOf(SiddhiFirstOutputConfig.class, config.getOutputConfig());
  }
}
