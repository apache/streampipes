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

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * The point types of the SunSpec information model and how they are read from Modbus registers.
 *
 * <p>Every type has a value that marks a point as not implemented by the device; {@link #decode}
 * returns {@code null} for it, so that such points can be left out of an event instead of being
 * reported as a misleading number.</p>
 */
public enum SunSpecPointType {

  INT16("int16"),
  UINT16("uint16"),
  COUNT("count"),
  ACC16("acc16"),
  ENUM16("enum16"),
  BITFIELD16("bitfield16"),
  PAD("pad"),
  SUNSSF("sunssf"),
  INT32("int32"),
  UINT32("uint32"),
  ACC32("acc32"),
  ENUM32("enum32"),
  BITFIELD32("bitfield32"),
  IPADDR("ipaddr"),
  FLOAT32("float32"),
  INT64("int64"),
  UINT64("uint64"),
  ACC64("acc64"),
  FLOAT64("float64"),
  STRING("string"),
  IPV6ADDR("ipv6addr"),
  EUI48("eui48");

  private static final int NOT_IMPLEMENTED_INT16 = 0x8000;
  private static final int NOT_IMPLEMENTED_UINT16 = 0xFFFF;
  private static final long NOT_IMPLEMENTED_INT32 = 0x80000000L;
  private static final long NOT_IMPLEMENTED_UINT32 = 0xFFFFFFFFL;

  private final String typeName;

  SunSpecPointType(String typeName) {
    this.typeName = typeName;
  }

  public String getTypeName() {
    return typeName;
  }

  public static Optional<SunSpecPointType> fromTypeName(String typeName) {
    return Arrays.stream(values())
        .filter(t -> t.typeName.equals(typeName))
        .findFirst();
  }

  /**
   * @return whether values of this type are integers that a scale factor may apply to
   */
  public boolean isScalable() {
    return switch (this) {
      case INT16, UINT16, COUNT, ACC16, INT32, UINT32, ACC32, INT64, UINT64, ACC64 -> true;
      default -> false;
    };
  }

  /**
   * Decodes a point from Modbus registers.
   *
   * @param registers unsigned 16-bit register values
   * @param offset    index of the point's first register
   * @param size      number of registers the point occupies
   * @return the value, or {@code null} if the device marks the point as not implemented or
   *     the registers do not cover the point
   */
  public Object decode(int[] registers, int offset, int size) {
    if (offset < 0 || size <= 0 || offset + size > registers.length) {
      return null;
    }
    return switch (this) {
      case INT16, SUNSSF -> {
        int raw = u16(registers, offset);
        yield raw == NOT_IMPLEMENTED_INT16 ? null : (int) (short) raw;
      }
      case UINT16, COUNT, ENUM16, BITFIELD16 -> {
        int raw = u16(registers, offset);
        yield raw == NOT_IMPLEMENTED_UINT16 ? null : raw;
      }
      case ACC16 -> {
        int raw = u16(registers, offset);
        yield raw == 0 ? null : raw;
      }
      case PAD -> null;
      case INT32 -> {
        long raw = u32(registers, offset);
        yield raw == NOT_IMPLEMENTED_INT32 ? null : (int) raw;
      }
      case UINT32, ENUM32, BITFIELD32 -> {
        long raw = u32(registers, offset);
        yield raw == NOT_IMPLEMENTED_UINT32 ? null : raw;
      }
      case ACC32 -> {
        long raw = u32(registers, offset);
        yield raw == 0 ? null : raw;
      }
      case IPADDR -> {
        long raw = u32(registers, offset);
        yield raw == 0 ? null : String.format("%d.%d.%d.%d",
            (raw >> 24) & 0xFF, (raw >> 16) & 0xFF, (raw >> 8) & 0xFF, raw & 0xFF);
      }
      case FLOAT32 -> {
        float value = Float.intBitsToFloat((int) u32(registers, offset));
        yield Float.isNaN(value) ? null : value;
      }
      case INT64 -> {
        long raw = u64(registers, offset);
        yield raw == Long.MIN_VALUE ? null : raw;
      }
      case UINT64 -> {
        long raw = u64(registers, offset);
        // values above Long.MAX_VALUE cannot be represented; the all-ones value marks "not implemented"
        yield raw < 0 ? null : raw;
      }
      case ACC64 -> {
        long raw = u64(registers, offset);
        yield raw == 0 ? null : raw;
      }
      case FLOAT64 -> {
        double value = Double.longBitsToDouble(u64(registers, offset));
        yield Double.isNaN(value) ? null : value;
      }
      case STRING -> decodeString(registers, offset, size);
      case IPV6ADDR -> decodeHex(registers, offset, size, ":", 0);
      case EUI48 -> decodeHex(registers, offset, size, ":", 1);
    };
  }

  private static int u16(int[] registers, int offset) {
    return registers[offset] & 0xFFFF;
  }

  private static long u32(int[] registers, int offset) {
    return ((long) u16(registers, offset) << 16) | u16(registers, offset + 1);
  }

  private static long u64(int[] registers, int offset) {
    return (u32(registers, offset) << 32) | u32(registers, offset + 2);
  }

  private static String decodeString(int[] registers, int offset, int size) {
    var bytes = new byte[size * 2];
    for (int i = 0; i < size; i++) {
      int raw = u16(registers, offset + i);
      bytes[2 * i] = (byte) (raw >> 8);
      bytes[2 * i + 1] = (byte) raw;
    }
    int length = 0;
    while (length < bytes.length && bytes[length] != 0) {
      length++;
    }
    var value = new String(bytes, 0, length, StandardCharsets.UTF_8).trim();
    return value.isEmpty() ? null : value;
  }

  /**
   * @param skipRegisters leading registers that are padding, e.g. the first register of an eui48
   */
  private static String decodeHex(int[] registers, int offset, int size, String separator, int skipRegisters) {
    var parts = new StringBuilder();
    boolean allZero = true;
    boolean allOnes = true;
    for (int i = skipRegisters; i < size; i++) {
      int raw = u16(registers, offset + i);
      allZero &= raw == 0;
      allOnes &= raw == NOT_IMPLEMENTED_UINT16;
      if (!parts.isEmpty()) {
        parts.append(separator);
      }
      parts.append(String.format("%04x", raw));
    }
    return allZero || allOnes ? null : parts.toString();
  }
}
