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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SunSpecSettingsTest {

  @Test
  void shouldBuildTheModbusConnectionString() {
    assertEquals("modbus-tcp:tcp://192.168.1.50:502?unit-identifier=126",
        settings("192.168.1.50", 502, 126).connectionString());
  }

  @Test
  void shouldRejectValuesOutOfRange() {
    assertThrows(IllegalArgumentException.class, () -> settings(" ", 502, 1));
    assertThrows(IllegalArgumentException.class, () -> settings("inverter", 0, 1));
    assertThrows(IllegalArgumentException.class, () -> settings("inverter", 65536, 1));
    assertThrows(IllegalArgumentException.class, () -> settings("inverter", 502, -1));
    assertThrows(IllegalArgumentException.class, () -> settings("inverter", 502, 256));
  }

  @Test
  void shouldReadTheBaseAddressSelection() {
    assertNull(SunSpecSettings.baseAddress(SunSpecSettings.AUTO_BASE_ADDRESS));
    assertNull(SunSpecSettings.baseAddress(null));
    assertEquals(50000, SunSpecSettings.baseAddress("50000"));
  }

  private static SunSpecSettings settings(String host, int port, int unitId) {
    return new SunSpecSettings(host, port, unitId, null, 5000, List.of(), true, false);
  }
}
