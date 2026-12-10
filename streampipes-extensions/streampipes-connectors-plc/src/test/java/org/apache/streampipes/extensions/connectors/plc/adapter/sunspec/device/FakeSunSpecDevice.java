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

import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecGroup;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecModelDefinition;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecModelRepository;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecPoint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * An in-memory SunSpec device for tests. Models are appended in order; values are set by point name,
 * so that tests do not depend on register offsets. Registers that no model sets read as
 * "not implemented" for unsigned types ({@code 0xFFFF}).
 */
public class FakeSunSpecDevice implements RegisterReader {

  private final int[] registers = new int[0x10000];
  private final boolean[] readable = new boolean[0x10000];
  private final List<int[]> reads = new ArrayList<>();
  private int nextAddress;

  public FakeSunSpecDevice(int baseAddress) {
    registers[baseAddress] = SunSpecDiscovery.MARKER_HIGH;
    registers[baseAddress + 1] = SunSpecDiscovery.MARKER_LOW;
    readable[baseAddress] = true;
    readable[baseAddress + 1] = true;
    nextAddress = baseAddress + 2;
  }

  /**
   * Appends a model with the given number of repetitions of its repeating group.
   *
   * @return a writer for the model's points
   */
  public ModelWriter addModel(int id, int groupRepetitions) {
    var definition = SunSpecModelRepository.getDefault().find(id).orElseThrow();
    var group = definition.group();
    int length = group.size() - 2;
    for (SunSpecGroup child : group.groups()) {
      length += groupRepetitions * child.size();
    }
    return addRawModel(id, length, definition);
  }

  public ModelWriter addModel(int id) {
    return addModel(id, 0);
  }

  /**
   * Appends a model this adapter does not know, e.g. a vendor model.
   */
  public void addUnknownModel(int id, int length) {
    addRawModel(id, length, null);
  }

  private ModelWriter addRawModel(int id, int length, SunSpecModelDefinition definition) {
    int address = nextAddress;
    Arrays.fill(registers, address, address + length + 2, 0);
    Arrays.fill(readable, address, address + length + 2, true);
    if (definition != null) {
      int position = fillNotImplemented(definition.group(), address);
      for (SunSpecGroup child : definition.group().groups()) {
        while (position < address + length + 2) {
          position = fillNotImplemented(child, position);
        }
      }
    }
    registers[address] = id;
    registers[address + 1] = length;
    nextAddress = address + length + 2;
    return new ModelWriter(address, definition);
  }

  private int fillNotImplemented(SunSpecGroup group, int address) {
    int position = address;
    for (SunSpecPoint point : group.points()) {
      var values = notImplemented(point);
      System.arraycopy(values, 0, registers, position, values.length);
      position += point.size();
    }
    return position;
  }

  private static int[] notImplemented(SunSpecPoint point) {
    var values = new int[point.size()];
    if (point.type() == null) {
      return values;
    }
    switch (point.type()) {
      case INT16, SUNSSF, PAD, INT32, INT64 -> values[0] = 0x8000;
      case UINT16, COUNT, ENUM16, BITFIELD16, UINT32, ENUM32, BITFIELD32, UINT64 -> Arrays.fill(values, 0xFFFF);
      case FLOAT32, FLOAT64 -> values[0] = 0x7FF8;
      default -> {
        // acc, string, ipaddr: all zero
      }
    }
    return values;
  }

  public void end() {
    registers[nextAddress] = SunSpecDiscovery.END_MARKER;
    registers[nextAddress + 1] = 0;
    readable[nextAddress] = true;
    readable[nextAddress + 1] = true;
  }

  public List<int[]> reads() {
    return reads;
  }

  @Override
  public int[] read(int address, int count) throws IOException {
    reads.add(new int[] {address, count});
    for (int i = address; i < address + count; i++) {
      if (i >= readable.length || !readable[i]) {
        throw new IOException("Illegal data address " + i);
      }
    }
    return Arrays.copyOfRange(registers, address, address + count);
  }

  public class ModelWriter {
    private final int address;
    private final SunSpecModelDefinition definition;

    ModelWriter(int address, SunSpecModelDefinition definition) {
      this.address = address;
      this.definition = definition;
    }

    public int address() {
      return address;
    }

    /**
     * Sets a top-level point to raw register values.
     */
    public ModelWriter set(String pointName, int... values) {
      return setAt(offsetOf(definition.group(), pointName), values);
    }

    /**
     * Sets a point in the given (1-based) instance of the model's repeating group.
     */
    public ModelWriter setInGroup(int instance, String pointName, int... values) {
      var group = definition.group();
      var child = group.groups().get(0);
      int offset = group.points().stream().mapToInt(SunSpecPoint::size).sum()
          + (instance - 1) * child.size()
          + offsetOf(child, pointName);
      return setAt(offset, values);
    }

    public ModelWriter setString(String pointName, String value) {
      var point = pointOf(definition.group(), pointName);
      var bytes = Arrays.copyOf(value.getBytes(StandardCharsets.UTF_8), point.size() * 2);
      var values = new int[point.size()];
      for (int i = 0; i < values.length; i++) {
        values[i] = ((bytes[2 * i] & 0xFF) << 8) | (bytes[2 * i + 1] & 0xFF);
      }
      return set(pointName, values);
    }

    private ModelWriter setAt(int offset, int... values) {
      for (int i = 0; i < values.length; i++) {
        registers[address + offset + i] = values[i] & 0xFFFF;
      }
      return this;
    }

    private SunSpecPoint pointOf(SunSpecGroup group, String name) {
      return group.points().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    private int offsetOf(SunSpecGroup group, String name) {
      int offset = 0;
      for (SunSpecPoint point : group.points()) {
        if (point.name().equals(name)) {
          return offset;
        }
        offset += point.size();
      }
      throw new IllegalArgumentException("No point " + name + " in group " + group.name());
    }
  }
}
