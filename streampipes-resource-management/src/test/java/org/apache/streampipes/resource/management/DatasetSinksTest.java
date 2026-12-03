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
package org.apache.streampipes.resource.management;

import org.apache.streampipes.dataexplorer.api.MeasureNameRules;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasetSinksTest {

  @Test
  void measureNamesFollowTheStorageRule() {
    var pipeline = pipeline(datasetSink("s1", "flow-rate line/1"), otherSink("s2"));

    assertEquals(Set.of("flow_rate_line_1"), DatasetSinks.measureNames(pipeline, MeasureNameRules::iotDb));
    assertEquals(Set.of("flow-rate line_1"), DatasetSinks.measureNames(pipeline, MeasureNameRules::influxDb));
  }

  @Test
  void configuredNameIsTheRawValue() {
    assertEquals(Optional.of("flow-rate line/1"), DatasetSinks.configuredName(datasetSink("s1", "flow-rate line/1")));
  }

  @Test
  void findsDatasetSinksById() {
    var pipeline = pipeline(datasetSink("s1", "a"), datasetSink("s2", "b"), otherSink("s3"));

    assertEquals(2, DatasetSinks.datasetSinks(pipeline).size());
    assertEquals("s2", DatasetSinks.datasetSinkById(pipeline, "s2").orElseThrow().getElementId());
    assertTrue(DatasetSinks.datasetSinkById(pipeline, "s3").isEmpty());
  }

  @Test
  void ignoresPipelinesWithoutSinksAndSinksWithoutName() {
    assertTrue(DatasetSinks.measureNames(new Pipeline(), MeasureNameRules::influxDb).isEmpty());
    assertTrue(DatasetSinks.measureNames(pipeline(datasetSink("s1", null)), MeasureNameRules::influxDb).isEmpty());
  }

  private static Pipeline pipeline(DataSinkInvocation... sinks) {
    var pipeline = new Pipeline();
    pipeline.setActions(List.of(sinks));
    return pipeline;
  }

  private static DataSinkInvocation datasetSink(String elementId, String measureName) {
    var name = new FreeTextStaticProperty(DatasetSinks.MEASURE_NAME_FIELD, "Name", "");
    name.setValue(measureName);
    var sink = new DataSinkInvocation();
    sink.setElementId(elementId);
    sink.setAppId(DatasetSinks.APP_ID);
    sink.setStaticProperties(List.of(name));
    return sink;
  }

  private static DataSinkInvocation otherSink(String elementId) {
    var sink = new DataSinkInvocation();
    sink.setElementId(elementId);
    sink.setAppId("org.example.sink");
    sink.setStaticProperties(List.of());
    return sink;
  }
}
