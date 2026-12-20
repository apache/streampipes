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
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecPoint;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecPointType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Turns the registers of one SunSpec model into event fields.
 *
 * <p>Fields are named {@code <prefix>_<point>}, e.g. {@code inverter_W}; points of a repeating
 * group get the group name and a 1-based index, e.g. {@code mppt_module_2_DCW}. Points the device
 * marks as not implemented are left out, and so are values whose scale factor is not implemented.</p>
 */
public class SunSpecDecoder {

  private static final String LABEL_SUFFIX = "_label";

  private final boolean applyScaleFactors;
  private final boolean includeEnumLabels;

  /**
   * @param applyScaleFactors multiply integer values by {@code 10^sf}; when off, the raw values and
   *                          the scale factor points are emitted
   * @param includeEnumLabels add a {@code <field>_label} text field for enum values with a symbol
   */
  public SunSpecDecoder(boolean applyScaleFactors, boolean includeEnumLabels) {
    this.applyScaleFactors = applyScaleFactors;
    this.includeEnumLabels = includeEnumLabels;
  }

  /**
   * @param registers the model's registers, starting with its {@code ID} and {@code L} header
   */
  public Map<String, Object> decode(SunSpecModelDefinition definition, String prefix, int[] registers) {
    var event = new LinkedHashMap<String, Object>();
    decodeGroup(definition.group(), registers, 0, prefix, Map.of(), true, event);
    return event;
  }

  /**
   * @return number of registers the group instance occupied
   */
  private int decodeGroup(SunSpecGroup group,
                          int[] registers,
                          int offset,
                          String prefix,
                          Map<String, Integer> inheritedScaleFactors,
                          boolean isModelRoot,
                          Map<String, Object> event) {
    var values = new ArrayList<DecodedPoint>();
    var valuesByName = new HashMap<String, Object>();
    int position = offset;
    for (SunSpecPoint point : group.points()) {
      Object value = point.type() != null ? point.type().decode(registers, position, point.size()) : null;
      values.add(new DecodedPoint(point, value));
      if (value != null) {
        valuesByName.put(point.name(), value);
      }
      position += point.size();
    }

    var scaleFactors = new HashMap<>(inheritedScaleFactors);
    for (DecodedPoint decoded : values) {
      if (decoded.point().type() == SunSpecPointType.SUNSSF && decoded.value() != null) {
        scaleFactors.put(decoded.point().name(), (Integer) decoded.value());
      }
    }

    for (DecodedPoint decoded : values) {
      emit(decoded, prefix, scaleFactors, isModelRoot, event);
    }

    for (SunSpecGroup child : group.groups()) {
      int childSize = child.size();
      int repetitions = repetitions(child, valuesByName, registers.length - position, childSize);
      for (int i = 1; i <= repetitions; i++) {
        var childPrefix = prefix + "_" + child.name() + "_" + i;
        position += decodeGroup(child, registers, position, childPrefix, scaleFactors, false, event);
      }
    }
    return position - offset;
  }

  private void emit(DecodedPoint decoded,
                    String prefix,
                    Map<String, Integer> scaleFactors,
                    boolean isModelRoot,
                    Map<String, Object> event) {
    var point = decoded.point();
    var value = decoded.value();
    if (value == null || point.type() == SunSpecPointType.PAD) {
      return;
    }
    if (isModelRoot && ("ID".equals(point.name()) || "L".equals(point.name()))) {
      return;
    }
    if (point.type() == SunSpecPointType.SUNSSF && applyScaleFactors) {
      return;
    }
    var fieldName = prefix + "_" + point.name();
    Object output = value;
    if (applyScaleFactors && point.scaleFactor() != null && point.type().isScalable()) {
      var exponent = resolveScaleFactor(point.scaleFactor(), scaleFactors);
      if (exponent == null) {
        return;
      }
      output = scale(((Number) value).longValue(), exponent);
    }
    event.put(fieldName, output);

    if (includeEnumLabels && !point.symbols().isEmpty() && isEnum(point.type())) {
      var label = point.symbols().get(((Number) value).longValue());
      if (label != null) {
        event.put(fieldName + LABEL_SUFFIX, label);
      }
    }
  }

  private static boolean isEnum(SunSpecPointType type) {
    return type == SunSpecPointType.ENUM16 || type == SunSpecPointType.ENUM32;
  }

  private static Integer resolveScaleFactor(String reference, Map<String, Integer> scaleFactors) {
    if (scaleFactors.containsKey(reference)) {
      return scaleFactors.get(reference);
    }
    try {
      return Integer.parseInt(reference);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * Scales in decimal, so that 2314 with a scale factor of -1 becomes exactly 231.4.
   */
  static double scale(long value, int exponent) {
    return BigDecimal.valueOf(value).scaleByPowerOfTen(exponent).doubleValue();
  }

  private static int repetitions(SunSpecGroup group,
                                 Map<String, Object> valuesByName,
                                 int remainingRegisters,
                                 int groupSize) {
    if (groupSize <= 0 || remainingRegisters <= 0) {
      return 0;
    }
    int byLength = remainingRegisters / groupSize;
    int fixed = group.fixedCount();
    if (fixed > 0) {
      return Math.min(fixed, byLength);
    }
    if (group.count() != null && valuesByName.get(group.count()) instanceof Number count) {
      return Math.min(count.intValue(), byLength);
    }
    return byLength;
  }

  private record DecodedPoint(SunSpecPoint point, Object value) {
  }
}
