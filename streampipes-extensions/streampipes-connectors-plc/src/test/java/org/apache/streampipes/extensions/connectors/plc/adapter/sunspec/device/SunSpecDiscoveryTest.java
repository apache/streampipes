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

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SunSpecDiscoveryTest {

  private final SunSpecDiscovery discovery = new SunSpecDiscovery();

  @Test
  void shouldWalkTheModelChainFromTheDefaultBaseAddress() throws Exception {
    var device = new FakeSunSpecDevice(40000);
    device.addModel(1);
    device.addModel(103);
    device.addUnknownModel(64001, 10);
    device.addModel(203);
    device.addModel(203);
    device.end();

    var models = discovery.discover(device, null);

    assertEquals(List.of(
        new DiscoveredModel(1, 1, 40002, 66),
        new DiscoveredModel(103, 1, 40070, 50),
        new DiscoveredModel(64001, 1, 40122, 10),
        new DiscoveredModel(203, 1, 40134, 105),
        new DiscoveredModel(203, 2, 40241, 105)
    ), models);
    assertEquals("203:2", models.get(4).key());
  }

  @Test
  void shouldFallBackToOtherBaseAddresses() throws Exception {
    var device = new FakeSunSpecDevice(0);
    device.addModel(1);
    device.end();

    var models = discovery.discover(device, null);

    assertEquals(List.of(new DiscoveredModel(1, 1, 2, 66)), models);
  }

  @Test
  void shouldUseAConfiguredBaseAddress() throws Exception {
    var device = new FakeSunSpecDevice(50000);
    device.addModel(1);
    device.end();

    assertEquals(1, discovery.discover(device, 50000).size());
    assertThrows(IOException.class, () -> discovery.discover(device, 40000));
  }

  @Test
  void shouldFailWithoutSunSpecMarker() {
    RegisterReader empty = (address, count) -> new int[count];
    var error = assertThrows(IOException.class, () -> discovery.discover(empty, null));
    assertEquals(true, error.getMessage().contains("No SunSpec marker"));
  }

  @Test
  void shouldFailWhenAModelExceedsTheRegisterSpace() {
    RegisterReader device = (address, count) -> switch (address) {
      case 40000 -> new int[] {SunSpecDiscovery.MARKER_HIGH, SunSpecDiscovery.MARKER_LOW};
      case 40002 -> new int[] {64001, 30000};
      default -> throw new IOException("Illegal data address " + address);
    };

    var error = assertThrows(IOException.class, () -> discovery.discover(device, null));
    assertEquals(true, error.getMessage().contains("exceeds the register space"), error.getMessage());
  }

  @Test
  void shouldKeepModelsWhenTheEndMarkerCannotBeRead() throws Exception {
    var device = new FakeSunSpecDevice(40000);
    device.addModel(1);
    device.addModel(103);
    // no end marker: the registers after the last model are not readable

    assertEquals(2, discovery.discover(device, null).size());
  }
}
