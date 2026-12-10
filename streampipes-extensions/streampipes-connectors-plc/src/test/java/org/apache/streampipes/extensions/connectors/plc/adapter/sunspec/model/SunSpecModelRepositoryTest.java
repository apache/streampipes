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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunSpecModelRepositoryTest {

  private final SunSpecModelRepository repository = SunSpecModelRepository.getDefault();

  @Test
  void shouldLoadAllBundledModelsWithKnownPointTypes() {
    for (int id : SunSpecModelRepository.SUPPORTED_MODEL_IDS) {
      var model = repository.find(id).orElseThrow();
      assertEquals(id, model.id());
      assertAllTypesKnown(model.group());
    }
    assertFalse(repository.supports(64001));
  }

  /**
   * The model lengths {@code L} of the SunSpec specification, plus the two header registers.
   */
  @Test
  void shouldMatchTheSpecifiedModelLengths() {
    var lengths = new TreeMap<Integer, Integer>(Map.of(
        1, 66, 101, 50, 102, 50, 103, 50, 111, 60, 112, 60, 113, 60, 120, 26, 124, 24));
    lengths.putAll(Map.of(201, 105, 202, 105, 203, 105, 204, 105, 211, 124, 212, 124, 213, 124, 214, 124));
    lengths.forEach((id, length) ->
        assertEquals(length + 2, repository.find(id).orElseThrow().group().size(), "length of model " + id));
  }

  @Test
  void shouldParseScaleFactorsUnitsAndRepeatingGroups() {
    var inverter = repository.find(103).orElseThrow().group();
    var power = inverter.points().stream().filter(p -> p.name().equals("W")).findFirst().orElseThrow();
    assertEquals(SunSpecPointType.INT16, power.type());
    assertEquals("W_SF", power.scaleFactor());
    assertEquals("W", power.units());

    var state = inverter.points().stream().filter(p -> p.name().equals("St")).findFirst().orElseThrow();
    assertEquals("MPPT", state.symbols().get(4L));

    var mppt = repository.find(160).orElseThrow().group();
    assertEquals(1, mppt.groups().size());
    assertEquals("module", mppt.groups().get(0).name());
    assertEquals(20, mppt.groups().get(0).size());
  }

  @Test
  void shouldGroupModelsOfOneKindUnderOnePrefix() {
    assertEquals("inverter", SunSpecModelRepository.fieldPrefix(103, "inverter_three_phase"));
    assertEquals("inverter", SunSpecModelRepository.fieldPrefix(113, "inverter_three_phase_float"));
    assertEquals("meter", SunSpecModelRepository.fieldPrefix(213, "ac_meter_abcn_float"));
    assertEquals("vendor", SunSpecModelRepository.fieldPrefix(64001, "vendor"));
  }

  private static void assertAllTypesKnown(SunSpecGroup group) {
    for (SunSpecPoint point : group.points()) {
      assertNotNull(point.type(), "unknown type of point " + point.name() + " in " + group.name());
      assertTrue(point.size() > 0);
    }
    group.groups().forEach(SunSpecModelRepositoryTest::assertAllTypesKnown);
  }
}
