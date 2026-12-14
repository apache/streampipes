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

package org.apache.streampipes.model.dataset;

import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasetSinkBindingTest {

  private static final String DATASET_ID = "dataset-id";
  private static final String DATASET_NAME = "machine data";

  @Test
  void recognizesDatasetSinksByAppId() {
    var otherSink = new DataSinkInvocation();
    otherSink.setAppId("org.apache.streampipes.sinks.other");

    assertTrue(DatasetSinkBinding.isDatasetSink(sink(DATASET_NAME, null)));
    assertFalse(DatasetSinkBinding.isDatasetSink(otherSink));
  }

  @Test
  void returnsDatasetSinksOfPipeline() {
    var datasetSink = sink(DATASET_NAME, null);
    var otherSink = new DataSinkInvocation();
    otherSink.setAppId("org.apache.streampipes.sinks.other");
    var pipeline = new Pipeline();
    pipeline.setActions(List.of(otherSink, datasetSink));

    assertEquals(List.of(datasetSink), DatasetSinkBinding.datasetSinks(pipeline));
  }

  @Test
  void readsAndWritesDatasetName() {
    var sink = sink(DATASET_NAME, null);

    assertEquals(Optional.of(DATASET_NAME), DatasetSinkBinding.getDatasetName(sink));

    DatasetSinkBinding.setDatasetName(sink, "renamed");

    assertEquals(Optional.of("renamed"), DatasetSinkBinding.getDatasetName(sink));
  }

  @Test
  void sinkWithoutPropertiesHasNoNameAndNoBinding() {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStaticProperties(null);

    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetName(sink));
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(sink));
  }

  @Test
  void blankDatasetIdMeansUnbound() {
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(sink(DATASET_NAME, null)));
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(sink(DATASET_NAME, " ")));
    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(sink(DATASET_NAME, DATASET_ID)));
  }

  @Test
  void setDatasetIdAddsThePropertyToSinksThatDoNotHaveItYet() {
    var sink = sinkWithoutIdProperty(DATASET_NAME);

    DatasetSinkBinding.setDatasetId(sink, DATASET_ID);

    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(sink));
    assertEquals(2, sink.getStaticProperties().size());
    var property = (FreeTextStaticProperty) sink.getStaticProperties().get(1);
    assertTrue(property.isOptional());
    assertEquals(DatasetSinkBinding.DATASET_ID_KEY, property.getInternalName());
  }

  @Test
  void ensureDatasetIdPropertyIsIdempotent() {
    var sink = sinkWithoutIdProperty(DATASET_NAME);

    DatasetSinkBinding.ensureDatasetIdProperty(sink);
    DatasetSinkBinding.setDatasetId(sink, DATASET_ID);
    DatasetSinkBinding.ensureDatasetIdProperty(sink);

    assertEquals(2, sink.getStaticProperties().size());
    assertEquals(Optional.of(DATASET_ID), DatasetSinkBinding.getDatasetId(sink));
  }

  @Test
  void clearDatasetIdUnbindsTheSink() {
    var sink = sink(DATASET_NAME, DATASET_ID);

    DatasetSinkBinding.clearDatasetId(sink);

    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(sink));
  }

  @Test
  void clearDatasetIdLeavesSinksWithoutThePropertyUntouched() {
    var sink = sinkWithoutIdProperty(DATASET_NAME);

    DatasetSinkBinding.clearDatasetId(sink);

    assertEquals(1, sink.getStaticProperties().size());
  }

  private DataSinkInvocation sink(String name, String datasetId) {
    var sink = sinkWithoutIdProperty(name);
    sink.getStaticProperties().add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId));
    return sink;
  }

  private DataSinkInvocation sinkWithoutIdProperty(String name) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name));
    sink.setStaticProperties(properties);
    return sink;
  }
}
