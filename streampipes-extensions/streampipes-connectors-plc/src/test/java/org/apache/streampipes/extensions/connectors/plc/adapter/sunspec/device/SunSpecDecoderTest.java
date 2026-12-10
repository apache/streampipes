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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device;

import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecModelRepository;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunSpecDecoderTest {

  private static final int SF_MINUS_1 = 0xFFFF;
  private static final int SF_MINUS_2 = 0xFFFE;

  private final SunSpecModelRepository repository = SunSpecModelRepository.getDefault();

  @Test
  void shouldApplyScaleFactorsAndSkipHeaderAndScaleFactorFields() throws Exception {
    var event = decode(threePhaseInverter(), 103, new SunSpecDecoder(true, false));

    assertEquals(452.3, event.get("inverter_W"));
    assertEquals(231.4, event.get("inverter_PhVphA"));
    assertEquals(49.98, event.get("inverter_Hz"));
    assertEquals(18234011.0, event.get("inverter_WH"));
    assertEquals(4, event.get("inverter_St"));
    assertFalse(event.containsKey("inverter_ID"));
    assertFalse(event.containsKey("inverter_L"));
    assertFalse(event.containsKey("inverter_W_SF"));
  }

  @Test
  void shouldLeaveOutNotImplementedPointsAndValuesWithoutScaleFactor() throws Exception {
    var event = decode(threePhaseInverter(), 103, new SunSpecDecoder(true, false));

    // PhVphC is not implemented (0xFFFF), VA has a value but VA_SF is not implemented
    assertFalse(event.containsKey("inverter_PhVphC"));
    assertFalse(event.containsKey("inverter_VA"));
    assertFalse(event.containsKey("inverter_Evt1"));
  }

  @Test
  void shouldEmitRawValuesAndScaleFactorsWhenScalingIsOff() throws Exception {
    var event = decode(threePhaseInverter(), 103, new SunSpecDecoder(false, false));

    assertEquals(4523, event.get("inverter_W"));
    assertEquals(-1, event.get("inverter_W_SF"));
    assertEquals(18234011L, event.get("inverter_WH"));
  }

  @Test
  void shouldAddEnumLabels() throws Exception {
    var event = decode(threePhaseInverter(), 103, new SunSpecDecoder(true, true));

    assertEquals("MPPT", event.get("inverter_St_label"));
  }

  @Test
  void shouldDecodeRepeatingGroupsWithTheModelsScaleFactors() throws Exception {
    var device = new FakeSunSpecDevice(40000);
    device.addModel(160, 2)
        .set("DCW_SF", SF_MINUS_1)
        .set("N", 2)
        .setInGroup(1, "DCW", 2401)
        .setInGroup(2, "DCW", 2217)
        .setInGroup(2, "IDStr", 0x5057, 0x3200, 0, 0, 0, 0, 0, 0);

    var event = decode(device, 160, new SunSpecDecoder(true, false));

    assertEquals(240.1, event.get("mppt_module_1_DCW"));
    assertEquals(221.7, event.get("mppt_module_2_DCW"));
    assertEquals("PW2", event.get("mppt_module_2_IDStr"));
    assertEquals(2, event.get("mppt_N"));
    assertFalse(event.containsKey("mppt_module_3_DCW"));
  }

  @Test
  void shouldDecodeFloatModelsWithoutScaling() throws Exception {
    var device = new FakeSunSpecDevice(40000);
    int bits = Float.floatToIntBits(-1830.5f);
    device.addModel(213).set("W", (bits >>> 16) & 0xFFFF, bits & 0xFFFF);

    var event = decode(device, 213, new SunSpecDecoder(true, false));

    assertEquals(-1830.5f, event.get("meter_W"));
    assertTrue(event.keySet().stream().allMatch(k -> k.startsWith("meter_")));
  }

  @Test
  void shouldScaleExactlyInDecimal() {
    assertEquals(231.4, SunSpecDecoder.scale(2314, -1));
    assertEquals(0.07, SunSpecDecoder.scale(7, -2));
    assertEquals(12000.0, SunSpecDecoder.scale(12, 3));
  }

  private FakeSunSpecDevice threePhaseInverter() {
    var device = new FakeSunSpecDevice(40000);
    device.addModel(103)
        .set("W", 4523)
        .set("W_SF", SF_MINUS_1)
        .set("PhVphA", 2314)
        .set("V_SF", SF_MINUS_1)
        .set("Hz", 4998)
        .set("Hz_SF", SF_MINUS_2)
        .set("WH", 0x0116, 0x3A9B)
        .set("WH_SF", 0)
        .set("VA", 4600)
        .set("St", 4);
    return device;
  }

  private Map<String, Object> decode(FakeSunSpecDevice device, int modelId, SunSpecDecoder decoder) throws Exception {
    var model = new SunSpecDiscovery().discover(device, null).get(0);
    var registers = device.read(model.address(), model.registerCount());
    var prefix = SunSpecModelRepository.fieldPrefix(modelId, null);
    return decoder.decode(repository.find(modelId).orElseThrow(), prefix, registers);
  }
}
