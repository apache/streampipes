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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunSpecDeviceReaderTest {

  private final SunSpecDeviceReader reader =
      new SunSpecDeviceReader(SunSpecModelRepository.getDefault(), true, false);

  private FakeSunSpecDevice device;

  @BeforeEach
  void setUp() {
    device = new FakeSunSpecDevice(40000);
    device.addModel(1)
        .setString("Mn", "Fronius")
        .setString("SN", "31234567");
    device.addModel(103)
        .set("W", 4523)
        .set("W_SF", 0xFFFF);
    device.addUnknownModel(64001, 10);
    device.addModel(203)
        .set("W", 1830)
        .set("W_SF", 0);
    device.addModel(203)
        .set("W", 410)
        .set("W_SF", 0);
    device.end();
  }

  @Test
  void shouldReadAllSupportedModelsIntoOneEvent() throws Exception {
    var supported = reader.discoverSupportedModels(device, null);
    var models = reader.selectModels(supported, List.of());

    var event = reader.read(device, models);

    assertInstanceOf(Long.class, event.get(SunSpecDeviceReader.TIMESTAMP_FIELD));
    assertEquals("Fronius", event.get("common_Mn"));
    assertEquals("31234567", event.get("common_SN"));
    assertEquals(452.3, event.get("inverter_W"));
    assertEquals(1830.0, event.get("meter_W"));
    assertEquals(410.0, event.get("meter2_W"));
    assertTrue(event.keySet().stream().noneMatch(k -> k.contains("64001")));
  }

  @Test
  void shouldReadEachModelInOneRequest() throws Exception {
    var models = reader.selectModels(reader.discoverSupportedModels(device, null), List.of());
    device.reads().clear();

    reader.read(device, models);

    assertEquals(4, device.reads().size());
    assertEquals(68, device.reads().get(0)[1]);
    assertEquals(52, device.reads().get(1)[1]);
  }

  @Test
  void shouldKeepFieldNamesWhenOnlySomeModelsAreSelected() throws Exception {
    var supported = reader.discoverSupportedModels(device, null);
    var models = reader.selectModels(supported, List.of("203:2"));

    var event = reader.read(device, models);

    assertEquals(410.0, event.get("meter2_W"), "the second meter keeps its name");
    assertFalse(event.containsKey("meter_W"));
    assertFalse(event.containsKey("inverter_W"));
  }

  @Test
  void shouldFailWhenNoSelectedModelIsOnTheDevice() throws Exception {
    var supported = reader.discoverSupportedModels(device, null);

    assertThrows(IOException.class, () -> reader.selectModels(supported, List.of("113:1")));
  }

  @Test
  void shouldFailWhenTheRegisterMapChanged() throws Exception {
    var models = reader.selectModels(reader.discoverSupportedModels(device, null), List.of("103:1"));
    var changed = new FakeSunSpecDevice(40000);
    changed.addModel(1);
    changed.addModel(113);
    changed.end();

    var error = assertThrows(IOException.class, () -> reader.read(changed, models));
    assertTrue(error.getMessage().contains("register map changed"));
  }

  @Test
  void shouldFailWhenAModelChangedItsLength() throws Exception {
    var models = reader.selectModels(reader.discoverSupportedModels(device, null), List.of("103:1"));
    var changed = new FakeSunSpecDevice(40000);
    changed.addModel(1);
    changed.addUnknownModel(103, 40);
    changed.addUnknownModel(64001, 20);
    changed.end();

    var error = assertThrows(IOException.class, () -> reader.read(changed, models));
    assertTrue(error.getMessage().contains("register map changed"), error.getMessage());
  }
}
