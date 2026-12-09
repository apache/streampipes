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

package org.apache.streampipes.wrapper.standalone.runtime;

import org.apache.streampipes.extensions.api.monitoring.IExtensionsLogger;
import org.apache.streampipes.extensions.api.pe.IStreamPipesDataSink;
import org.apache.streampipes.extensions.api.pe.context.EventSinkRuntimeContext;
import org.apache.streampipes.extensions.api.pe.param.IDataSinkParameters;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.KafkaTransportProtocol;
import org.apache.streampipes.wrapper.standalone.manager.ProtocolManager;
import org.apache.streampipes.wrapper.standalone.routing.StandaloneSpInputCollector;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class StandaloneRuntimeSubscriptionTest {

  @Test
  void eachInputSubscribesWithIdDerivedFromPipelineElementAndIndex() {
    var first = new KafkaTransportProtocol("ignored", 9092, "first-topic");
    var second = new KafkaTransportProtocol("ignored", 9092, "second-topic");
    var invocation = new DataSinkInvocation();
    invocation.setElementId("sink-1");
    invocation.setCorrespondingPipeline("pipeline-1");
    invocation.setInputStreams(List.of(stream(first), stream(second)));
    var context = mock(EventSinkRuntimeContext.class);
    when(context.getLogger()).thenReturn(mock(IExtensionsLogger.class));

    try (var protocolManager = mockStatic(ProtocolManager.class)) {
      protocolManager.when(() -> ProtocolManager.findInputCollector(any(), anyBoolean(), anyString()))
          .thenAnswer(call -> mock(StandaloneSpInputCollector.class));
      var runtime = new StandaloneEventSinkRuntime();

      runtime.startRuntime(invocation, mock(IStreamPipesDataSink.class), mock(IDataSinkParameters.class), context);

      protocolManager.verify(() -> ProtocolManager.findInputCollector(first, false, "sp-pipeline_2d1-sink_2d1-0"));
      protocolManager.verify(() -> ProtocolManager.findInputCollector(eq(second), eq(false),
          eq("sp-pipeline_2d1-sink_2d1-1")));
    }
  }

  private static SpDataStream stream(KafkaTransportProtocol protocol) {
    var grounding = new EventGrounding();
    grounding.setTransportProtocol(protocol);
    var stream = new SpDataStream();
    stream.setEventGrounding(grounding);
    return stream;
  }
}
