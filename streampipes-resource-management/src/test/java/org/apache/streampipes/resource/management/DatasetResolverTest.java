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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatasetResolverTest {

  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final DatasetResolver resolver = new DatasetResolver(datasetStorage);
  private final DatasetMetadata machine = dataset("machine-id", "machine");
  private final DatasetMetadata robot = dataset("robot-id", "robot");

  @BeforeEach
  void setUp() {
    List.of(machine, robot).forEach(dataset -> {
      when(datasetStorage.getElementById(dataset.getElementId())).thenReturn(dataset);
      when(datasetStorage.getByMeasureName(dataset.getMeasureName())).thenReturn(dataset);
    });
  }

  @Test
  void identifierIsTheElementIdFirstAndTheCurrentNameOtherwise() {
    assertEquals(Optional.of(machine), resolver.resolve("machine-id"));
    assertEquals(Optional.of(machine), resolver.resolve("machine"));
    assertEquals(Optional.empty(), resolver.resolve("unknown"));
    assertEquals(Optional.empty(), resolver.resolve((String) null));
  }

  @Test
  void identifierIsNotTrimmed() {
    assertEquals(Optional.empty(), resolver.resolve(" machine "));
  }

  @Test
  void referenceWithTheIdOfADatasetIgnoresItsName() {
    assertEquals(Optional.of(machine), resolver.resolve("machine-id", "robot"));
  }

  @Test
  void referenceWithoutIdOrWithAnUnknownIdIsResolvedByName() {
    assertEquals(Optional.of(robot), resolver.resolve(null, "robot"));
    assertEquals(Optional.of(robot), resolver.resolve(" ", "robot"));
    assertEquals(Optional.of(robot), resolver.resolve("deleted-id", "robot"));
    assertEquals(Optional.empty(), resolver.resolve("deleted-id", null));
  }

  @Test
  void untrimmedNameFindsTheDatasetWithTheTrimmedNameUnlessTheExactNameExists() {
    assertEquals(Optional.of(robot), resolver.resolve(null, " robot "));

    var untrimmed = dataset("untrimmed-id", " robot ");
    when(datasetStorage.getByMeasureName(" robot ")).thenReturn(untrimmed);

    assertEquals(Optional.of(untrimmed), resolver.resolve(null, " robot "));
  }

  @Test
  void resolvesTheDatasetOfASink() {
    assertEquals(Optional.of(machine), resolver.resolve(sink("old name", "machine-id")));
    assertEquals(Optional.of(robot), resolver.resolve(sink("robot", null)));
    assertEquals(Optional.empty(), resolver.resolve(sink("unknown", null)));
  }

  @Test
  void currentNameIsTheNameOfTheBoundDatasetAndTheCarriedNameOtherwise() {
    assertEquals(Optional.of("machine"), resolver.currentName(sink("old name", "machine-id")));
    assertEquals(Optional.of("carried"), resolver.currentName(sink("carried", null)));
    assertEquals(Optional.of("carried"), resolver.currentName(sink("carried", "deleted-id")));
    assertEquals(Optional.of("machine"), resolver.currentName(sourceConfig("machine-id", "old name")));
  }

  @Test
  void referencesByIdEvenIfTheNameDiffers() {
    assertTrue(resolver.references(sourceConfig("machine-id", "old name"), machine));
    assertTrue(resolver.references(sink("old name", "machine-id"), machine));
  }

  @Test
  void referencesByNameWithoutId() {
    assertTrue(resolver.references(sourceConfig(null, "machine"), machine));
    assertTrue(resolver.references(sink(" machine ", null), machine));
    assertFalse(resolver.references(sourceConfig(null, "robot"), machine));
  }

  @Test
  void idOfAnotherExistingDatasetWinsOverTheName() {
    assertFalse(resolver.references(sourceConfig("robot-id", "machine"), machine));
    assertFalse(resolver.references(sink("machine", "robot-id"), machine));
  }

  @Test
  void fallsBackToTheNameIfTheIdDoesNotBelongToAnyDataset() {
    assertTrue(resolver.references(sourceConfig("deleted-id", "machine"), machine));
    assertTrue(resolver.references(sink("machine", "deleted-id"), machine));
  }

  @Test
  void untrimmedNameDoesNotReferenceTheTrimmedDatasetIfADatasetHasTheExactName() {
    var untrimmed = dataset("untrimmed-id", " machine ");
    when(datasetStorage.getByMeasureName(" machine ")).thenReturn(untrimmed);

    assertFalse(resolver.references(sink(" machine ", null), machine));
    assertFalse(resolver.references(sourceConfig(null, " machine "), machine));
    assertTrue(resolver.references(sink(" machine ", null), untrimmed));
  }

  @Test
  void preloadedDatasetsDecideWhetherAnIdOrANameExists() {
    assertFalse(DatasetResolver.references(
        sourceConfig("other-id", "machine"), machine, id -> true, name -> false));
    assertTrue(DatasetResolver.references(
        sourceConfig("other-id", "machine"), machine, id -> false, name -> false));
    assertTrue(DatasetResolver.references(
        sourceConfig(null, " machine "), machine, id -> false, name -> false));
    assertFalse(DatasetResolver.references(
        sourceConfig(null, " machine "), machine, id -> false, name -> true));
  }

  private static DataSinkInvocation sink(String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStaticProperties(new ArrayList<>(List.of(
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name),
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId))));
    return sink;
  }

  private static Map<String, Object> sourceConfig(String datasetId, String name) {
    var sourceConfig = new HashMap<String, Object>();
    sourceConfig.put("datasetId", datasetId);
    sourceConfig.put("measureName", name);
    return sourceConfig;
  }

  private static DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
