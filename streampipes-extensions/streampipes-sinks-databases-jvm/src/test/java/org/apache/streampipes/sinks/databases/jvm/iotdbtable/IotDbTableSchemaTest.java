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
import org.apache.streampipes.model.schema.EventPropertyList;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.vocabulary.XSD;

import org.apache.tsfile.enums.ColumnCategory;
import org.apache.tsfile.enums.TSDataType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IotDbTableSchemaTest {

  static EventPropertyPrimitive primitive(String name, String type) {
    var property = new EventPropertyPrimitive();
    property.setRuntimeName(name);
    property.setRuntimeType(type);
    return property;
  }

  static List<EventProperty> properties() {
    var list = new EventPropertyList();
    list.setRuntimeName("values");
    return List.of(
        primitive("timestamp", XSD.LONG.toString()),
        primitive("device", XSD.STRING.toString()),
        primitive("model", XSD.STRING.toString()),
        primitive("temperature", XSD.DOUBLE.toString()),
        primitive("count", XSD.INTEGER.toString()),
        primitive("total", XSD.LONG.toString()),
        primitive("ratio", XSD.FLOAT.toString()),
        primitive("active", XSD.BOOLEAN.toString()),
        list);
  }

  @Test
  void from_mapsColumnsByCategoryAndType() {
    var schema = IotDbTableSchema.from(properties(), "timestamp", List.of("device"), List.of("model"));

    assertEquals(List.of(
        new IotDbTableColumn("device", TSDataType.STRING, ColumnCategory.TAG),
        new IotDbTableColumn("model", TSDataType.STRING, ColumnCategory.ATTRIBUTE),
        new IotDbTableColumn("temperature", TSDataType.DOUBLE, ColumnCategory.FIELD),
        new IotDbTableColumn("count", TSDataType.INT32, ColumnCategory.FIELD),
        new IotDbTableColumn("total", TSDataType.INT64, ColumnCategory.FIELD),
        new IotDbTableColumn("ratio", TSDataType.FLOAT, ColumnCategory.FIELD),
        new IotDbTableColumn("active", TSDataType.BOOLEAN, ColumnCategory.FIELD)),
        schema.getColumns());
    assertEquals(List.of("values"), schema.getIgnoredProperties());
  }

  @Test
  void from_nonStringTagIsStoredAsString() {
    var schema = IotDbTableSchema.from(properties(), "timestamp", List.of("count"), List.of());

    assertEquals(new IotDbTableColumn("count", TSDataType.STRING, ColumnCategory.TAG), schema.getColumns().get(0));
  }

  @Test
  void from_rejectsInvalidMappings() {
    assertThrows(SpRuntimeException.class,
        () -> IotDbTableSchema.from(properties(), "timestamp", List.of("timestamp"), List.of()));
    assertThrows(SpRuntimeException.class,
        () -> IotDbTableSchema.from(properties(), "timestamp", List.of("device"), List.of("device")));
    assertThrows(SpRuntimeException.class,
        () -> IotDbTableSchema.from(properties(), "timestamp", List.of("values"), List.of()));
    assertThrows(SpRuntimeException.class,
        () -> IotDbTableSchema.from(properties(), "missing", List.of(), List.of()));
  }

  @Test
  void from_requiresAtLeastOneField() {
    var props = List.<EventProperty>of(
        primitive("timestamp", XSD.LONG.toString()),
        primitive("device", XSD.STRING.toString()));

    assertThrows(SpRuntimeException.class,
        () -> IotDbTableSchema.from(props, "timestamp", List.of("device"), List.of()));
  }
}
