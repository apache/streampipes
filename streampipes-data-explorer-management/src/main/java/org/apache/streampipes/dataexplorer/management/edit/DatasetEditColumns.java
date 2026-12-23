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

package org.apache.streampipes.dataexplorer.management.edit;

import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.ExactIntegers;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.vocabulary.SO;
import org.apache.streampipes.vocabulary.XSD;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The columns of a dataset by their role for editing. */
final class DatasetEditColumns {
  private final Map<String, EventProperty> measurements = new LinkedHashMap<>();
  private final List<String> dimensions = new ArrayList<>();

  DatasetEditColumns(DatasetMetadata dataset) {
    // The timestamp property is the time of an event, not one of its values.
    var timestamp = dataset.getTimestampField() == null ? null : dataset.getTimestampFieldName();
    if (dataset.getEventSchema() == null || dataset.getEventSchema().getEventProperties() == null) {
      return;
    }
    for (var property : dataset.getEventSchema().getEventProperties()) {
      var name = property.getRuntimeName();
      if (name == null || name.equals(timestamp)) {
        continue;
      }
      if (property instanceof EventPropertyPrimitive
          && PropertyScope.DIMENSION_PROPERTY.name().equals(property.getPropertyScope())) {
        dimensions.add(name);
      } else {
        measurements.put(name, property);
      }
    }
  }

  List<String> dimensions() {
    return dimensions;
  }

  List<String> measurements() {
    return List.copyOf(measurements.keySet());
  }

  /** Measurement columns that hold whole numbers. */
  List<String> integers() {
    return measurements.entrySet().stream()
        .filter(entry -> entry.getValue() instanceof EventPropertyPrimitive primitive
            && (XSD.INTEGER.toString().equals(primitive.getRuntimeType())
            || XSD.LONG.toString().equals(primitive.getRuntimeType())))
        .map(Map.Entry::getKey)
        .toList();
  }

  boolean isDimension(String column) {
    return dimensions.contains(column);
  }

  void requireText(String column) {
    if (isDimension(column)) {
      return;
    }
    if (!(measurements.get(column) instanceof EventPropertyPrimitive primitive)
        || !XSD.STRING.toString().equals(primitive.getRuntimeType())) {
      throw new IllegalArgumentException("Column '%s' is not a text column of this dataset".formatted(column));
    }
  }

  DatasetRowKey completeKey(DatasetRowKey key) {
    if (key == null) {
      throw new IllegalArgumentException("A row key is required");
    }
    for (var name : key.dimensions().keySet()) {
      if (!dimensions.contains(name)) {
        throw new IllegalArgumentException("'%s' is not a dimension of this dataset".formatted(name));
      }
    }
    Map<String, String> complete = new LinkedHashMap<>();
    for (var dimension : dimensions) {
      var value = key.dimensions().get(dimension);
      complete.put(dimension, value == null || value.isEmpty() ? null : value);
    }
    return new DatasetRowKey(key.timestamp(), complete);
  }

  Object coerce(String column, Object value) {
    if (isDimension(column)) {
      throw new IllegalArgumentException(
          "Dimension '%s' identifies the row; change it with search and replace".formatted(column));
    }
    if (!(measurements.get(column) instanceof EventPropertyPrimitive primitive)) {
      throw new IllegalArgumentException("Column '%s' cannot be edited".formatted(column));
    }
    if (value == null || value instanceof String text && text.isEmpty() && !isText(primitive)) {
      throw new IllegalArgumentException("A value for column '%s' is required".formatted(column));
    }
    var type = primitive.getRuntimeType();
    try {
      if (XSD.INTEGER.toString().equals(type) || XSD.LONG.toString().equals(type)) {
        return ExactIntegers.toLong(value);
      } else if (XSD.FLOAT.toString().equals(type) || XSD.DOUBLE.toString().equals(type)
          || SO.NUMBER.equals(type)) {
        double number = value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString().trim());
        if (!Double.isFinite(number)) {
          throw new NumberFormatException();
        }
        return number;
      } else if (XSD.BOOLEAN.toString().equals(type)) {
        return bool(value);
      }
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("'%s' is not a valid value for column '%s'".formatted(value, column));
    }
    if (!(value instanceof String)) {
      throw new IllegalArgumentException("Column '%s' requires a text value".formatted(column));
    }
    return value;
  }

  private boolean isText(EventPropertyPrimitive primitive) {
    return XSD.STRING.toString().equals(primitive.getRuntimeType());
  }

  private Object bool(Object value) {
    if (value instanceof Boolean) {
      return value;
    }
    var text = value.toString().trim();
    if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
      return Boolean.parseBoolean(text);
    }
    throw new NumberFormatException();
  }
}
