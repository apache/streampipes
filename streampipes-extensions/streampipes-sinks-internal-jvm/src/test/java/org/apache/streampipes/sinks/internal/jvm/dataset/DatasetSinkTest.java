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

package org.apache.streampipes.sinks.internal.jvm.dataset;

import org.apache.streampipes.client.api.IDatasetMetadataApi;
import org.apache.streampipes.client.api.IStreamPipesClient;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.dataset.RetentionTimeConfig;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatasetSinkTest {

  private final IStreamPipesClient client = mock(IStreamPipesClient.class);
  private final IDatasetMetadataApi datasetApi = mock(IDatasetMetadataApi.class);
  private final DatasetSink sink = new DatasetSink();

  @BeforeEach
  void setUp() {
    when(client.datasetMetadataApi()).thenReturn(datasetApi);
  }

  @Test
  void declaresVersion3WithAnOptionalDatasetId() {
    var description = sink.declareConfig().getDescription();

    assertEquals(DatasetSinkBinding.APP_ID, description.getAppId());
    assertEquals(3, description.getVersion());
    var datasetId = description.getStaticProperties().stream()
        .filter(property -> DatasetSinkBinding.DATASET_ID_KEY.equals(property.getInternalName()))
        .findFirst()
        .orElseThrow();
    assertInstanceOf(FreeTextStaticProperty.class, datasetId);
    assertTrue(datasetId.isOptional());
  }

  @Test
  void boundSinkRegistersWithTheElementIdOfItsDatasetAndKeepsItsRetention() {
    var retention = new RetentionTimeConfig();
    var stored = new DatasetMetadata();
    stored.setRetentionTime(retention);
    when(datasetApi.get("dataset-id")).thenReturn(Optional.of(stored));

    var measure = sink.makeMeasure(invocation("old name", "dataset-id"), "s0::timestamp", new EventSchema(), client);

    assertEquals("dataset-id", measure.getElementId());
    assertEquals("old name", measure.getMeasureName());
    assertSame(retention, measure.getRetentionTime());
    verify(datasetApi, never()).getByDatasetName(any());
  }

  @Test
  void unboundSinkRegistersByNameAndKeepsTheRetentionOfTheDatasetWithThatName() {
    var retention = new RetentionTimeConfig();
    var stored = new DatasetMetadata();
    stored.setRetentionTime(retention);
    when(datasetApi.getByDatasetName("machine")).thenReturn(Optional.of(stored));

    var measure = sink.makeMeasure(invocation("machine", null), "s0::timestamp", new EventSchema(), client);

    assertNull(measure.getElementId());
    assertEquals("machine", measure.getMeasureName());
    assertSame(retention, measure.getRetentionTime());
  }

  @Test
  void sinkThatWasNotMigratedYetRegistersByName() {
    var invocation = invocation("machine", null);
    invocation.getStaticProperties().remove(1);
    when(datasetApi.getByDatasetName("machine")).thenReturn(Optional.empty());

    var measure = sink.makeMeasure(invocation, "s0::timestamp", new EventSchema(), client);

    assertNull(measure.getElementId());
    assertNull(measure.getRetentionTime());
  }

  private DataSinkInvocation invocation(String name, String datasetId) {
    var invocation = new DataSinkInvocation();
    invocation.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name));
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId));
    invocation.setStaticProperties(properties);
    return invocation;
  }
}
