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

package org.apache.streampipes.sinks.databases.jvm.iotdbtable;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.vocabulary.XSD;

import org.apache.tsfile.enums.ColumnCategory;
import org.apache.tsfile.enums.TSDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Maps the properties of an event schema to the columns of an IoTDB table.
 *
 * <p>The timestamp property is written to the {@code TIME} column. Tag properties are written to
 * {@code TAG} columns and attribute properties to {@code ATTRIBUTE} columns, both as {@code STRING}.
 * All other top-level primitive properties are written to {@code FIELD} columns.</p>
 */
public final class IotDbTableSchema {

  private final String timestampProperty;
  private final List<IotDbTableColumn> columns;
  private final List<String> ignoredProperties;

  private IotDbTableSchema(String timestampProperty,
                           List<IotDbTableColumn> columns,
                           List<String> ignoredProperties) {
    this.timestampProperty = timestampProperty;
    this.columns = List.copyOf(columns);
    this.ignoredProperties = List.copyOf(ignoredProperties);
  }

  public static IotDbTableSchema from(List<EventProperty> properties,
                                      String timestampProperty,
                                      List<String> tagProperties,
                                      List<String> attributeProperties) {
    if (timestampProperty == null || timestampProperty.isBlank()) {
      throw new SpRuntimeException("A timestamp property is required");
    }
    var tags = new LinkedHashSet<>(tagProperties);
    var attributes = new LinkedHashSet<>(attributeProperties);
    if (tags.contains(timestampProperty) || attributes.contains(timestampProperty)) {
      throw new SpRuntimeException(
          "The timestamp property '%s' cannot be used as tag or attribute".formatted(timestampProperty));
    }
    Set<String> overlap = new HashSet<>(tags);
    overlap.retainAll(attributes);
    if (!overlap.isEmpty()) {
      throw new SpRuntimeException("Properties cannot be both tag and attribute: " + overlap);
    }

    var primitiveNames = new LinkedHashSet<String>();
    for (EventProperty property : properties) {
      if (property instanceof EventPropertyPrimitive) {
        primitiveNames.add(property.getRuntimeName());
      }
    }
    if (!primitiveNames.contains(timestampProperty)) {
      throw new SpRuntimeException(
          "The timestamp property '%s' is not a top-level primitive property".formatted(timestampProperty));
    }
    requireTopLevelPrimitives("Tag", tags, primitiveNames);
    requireTopLevelPrimitives("Attribute", attributes, primitiveNames);

    var columns = new ArrayList<IotDbTableColumn>();
    tags.forEach(name -> columns.add(new IotDbTableColumn(name, TSDataType.STRING, ColumnCategory.TAG)));
    attributes.forEach(name -> columns.add(new IotDbTableColumn(name, TSDataType.STRING, ColumnCategory.ATTRIBUTE)));

    var ignored = new ArrayList<String>();
    boolean hasField = false;
    for (EventProperty property : properties) {
      String name = property.getRuntimeName();
      if (name.equals(timestampProperty) || tags.contains(name) || attributes.contains(name)) {
        continue;
      }
      if (property instanceof EventPropertyPrimitive primitive) {
        columns.add(new IotDbTableColumn(name, toDataType(primitive.getRuntimeType()), ColumnCategory.FIELD));
        hasField = true;
      } else {
        ignored.add(name);
      }
    }
    if (!hasField) {
      throw new SpRuntimeException("At least one primitive property must be written as a field");
    }
    return new IotDbTableSchema(timestampProperty, columns, ignored);
  }

  static TSDataType toDataType(String runtimeType) {
    if (runtimeType == null) {
      return TSDataType.STRING;
    }
    if (runtimeType.equals(XSD.BOOLEAN.toString())) {
      return TSDataType.BOOLEAN;
    }
    if (runtimeType.equals(XSD.INTEGER.toString())
        || runtimeType.equals(XSD.INT.toString())
        || runtimeType.equals(XSD.SHORT.toString())) {
      return TSDataType.INT32;
    }
    if (runtimeType.equals(XSD.LONG.toString())) {
      return TSDataType.INT64;
    }
    if (runtimeType.equals(XSD.FLOAT.toString())) {
      return TSDataType.FLOAT;
    }
    if (runtimeType.equals(XSD.DOUBLE.toString()) || runtimeType.equals(XSD.DECIMAL.toString())) {
      return TSDataType.DOUBLE;
    }
    return TSDataType.STRING;
  }

  private static void requireTopLevelPrimitives(String kind, Set<String> names, Set<String> primitiveNames) {
    for (String name : names) {
      if (!primitiveNames.contains(name)) {
        throw new SpRuntimeException(
            "%s property '%s' is not a top-level primitive property".formatted(kind, name));
      }
    }
  }

  public String getTimestampProperty() {
    return timestampProperty;
  }

  public List<IotDbTableColumn> getColumns() {
    return columns;
  }

  public List<String> getIgnoredProperties() {
    return ignoredProperties;
  }
}
