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

package org.apache.streampipes.sinks.internal.jvm.dataset.migrations;

import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.sdk.extractor.DataSinkParameterExtractor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DatasetSinkMigrationV3Test {

  private final DatasetSinkMigrationV3 migration = new DatasetSinkMigrationV3();

  @Test
  void migratesFromVersion2ToVersion3() {
    assertEquals(DatasetSinkBinding.APP_ID, migration.config().targetAppId());
    assertEquals(2, migration.config().fromVersion());
    assertEquals(3, migration.config().toVersion());
  }

  @Test
  void addsEmptyOptionalDatasetIdAndKeepsTheDatasetName() {
    var sink = sink();

    var result = migration.migrate(sink, mock(DataSinkParameterExtractor.class));

    assertTrue(result.success());
    var properties = result.element().getStaticProperties();
    assertEquals(2, properties.size());
    var datasetId = assertInstanceOf(FreeTextStaticProperty.class, properties.get(1));
    assertEquals(DatasetSinkBinding.DATASET_ID_KEY, datasetId.getInternalName());
    assertTrue(datasetId.isOptional());
    assertNull(datasetId.getValue());
    assertEquals(Optional.of("machine"), DatasetSinkBinding.getDatasetName(result.element()));
    assertEquals(Optional.empty(), DatasetSinkBinding.getDatasetId(result.element()));
  }

  @Test
  void keepsABindingThatWasSetBeforeTheSinkWasMigrated() {
    var sink = sink();
    DatasetSinkBinding.setDatasetId(sink, "dataset-id");

    var result = migration.migrate(sink, mock(DataSinkParameterExtractor.class));

    assertEquals(2, result.element().getStaticProperties().size());
    assertEquals(Optional.of("dataset-id"), DatasetSinkBinding.getDatasetId(result.element()));
  }

  private DataSinkInvocation sink() {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    var properties = new ArrayList<StaticProperty>();
    properties.add(FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, "machine"));
    sink.setStaticProperties(properties);
    return sink;
  }
}
