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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SunSpecPointTypeTest {

  @Test
  void shouldDecodeSignedAndUnsigned16BitValues() {
    assertEquals(-2, SunSpecPointType.INT16.decode(new int[] {0xFFFE}, 0, 1));
    assertEquals(-1, SunSpecPointType.SUNSSF.decode(new int[] {0xFFFF}, 0, 1));
    assertEquals(65534, SunSpecPointType.UINT16.decode(new int[] {0xFFFE}, 0, 1));
    assertEquals(42, SunSpecPointType.ACC16.decode(new int[] {42}, 0, 1));
  }

  @Test
  void shouldReturnNullForNotImplementedValues() {
    assertNull(SunSpecPointType.INT16.decode(new int[] {0x8000}, 0, 1));
    assertNull(SunSpecPointType.SUNSSF.decode(new int[] {0x8000}, 0, 1));
    assertNull(SunSpecPointType.UINT16.decode(new int[] {0xFFFF}, 0, 1));
    assertNull(SunSpecPointType.ENUM16.decode(new int[] {0xFFFF}, 0, 1));
    assertNull(SunSpecPointType.ACC16.decode(new int[] {0}, 0, 1));
    assertNull(SunSpecPointType.INT32.decode(new int[] {0x8000, 0}, 0, 2));
    assertNull(SunSpecPointType.UINT32.decode(new int[] {0xFFFF, 0xFFFF}, 0, 2));
    assertNull(SunSpecPointType.BITFIELD32.decode(new int[] {0xFFFF, 0xFFFF}, 0, 2));
    assertNull(SunSpecPointType.ACC32.decode(new int[] {0, 0}, 0, 2));
    assertNull(SunSpecPointType.FLOAT32.decode(new int[] {0x7FC0, 0}, 0, 2));
    assertNull(SunSpecPointType.STRING.decode(new int[] {0, 0, 0}, 0, 3));
    assertNull(SunSpecPointType.PAD.decode(new int[] {0x8000}, 0, 1));
  }

  @Test
  void shouldDecode32And64BitValuesBigEndian() {
    assertEquals(0x0001_0002L, SunSpecPointType.ACC32.decode(new int[] {0x0001, 0x0002}, 0, 2));
    assertEquals(4_000_000_000L, SunSpecPointType.UINT32.decode(new int[] {0xEE6B, 0x2800}, 0, 2));
    assertEquals(-5, SunSpecPointType.INT32.decode(new int[] {0xFFFF, 0xFFFB}, 0, 2));
    assertEquals(231.5f, SunSpecPointType.FLOAT32.decode(floatRegisters(231.5f), 0, 2));
    assertEquals(1L << 40, SunSpecPointType.ACC64.decode(new int[] {0, 0x0100, 0, 0}, 0, 4));
  }

  @Test
  void shouldDecodeStringsUpToTheFirstNul() {
    // "Fronius" followed by NUL padding
    var registers = new int[] {0x4672, 0x6F6E, 0x6975, 0x7300, 0, 0};
    assertEquals("Fronius", SunSpecPointType.STRING.decode(registers, 0, 6));
  }

  @Test
  void shouldDecodeIpAddress() {
    assertEquals("192.168.1.50", SunSpecPointType.IPADDR.decode(new int[] {0xC0A8, 0x0132}, 0, 2));
  }

  @Test
  void shouldReturnNullWhenRegistersDoNotCoverThePoint() {
    assertNull(SunSpecPointType.UINT32.decode(new int[] {1}, 0, 2));
  }

  @Test
  void shouldResolveTypesByName() {
    assertEquals(SunSpecPointType.BITFIELD32, SunSpecPointType.fromTypeName("bitfield32").orElseThrow());
    assertEquals(true, SunSpecPointType.fromTypeName("unknown").isEmpty());
  }

  private static int[] floatRegisters(float value) {
    int bits = Float.floatToIntBits(value);
    return new int[] {(bits >>> 16) & 0xFFFF, bits & 0xFFFF};
  }
}
