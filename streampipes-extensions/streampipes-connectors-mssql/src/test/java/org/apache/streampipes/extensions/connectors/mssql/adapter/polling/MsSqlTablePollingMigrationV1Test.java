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

package org.apache.streampipes.extensions.connectors.mssql.adapter.polling;

import org.apache.streampipes.extensions.connectors.mssql.MsSqlConnectorsModuleExport;
import org.apache.streampipes.model.staticproperty.CollectionStaticProperty;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MsSqlTablePollingMigrationV1Test {

  @Test
  void addsAnEmptyEditableCollectionAndPreservesExistingSettingsOnRetry() {
    var adapter = new MsSqlTablePollingAdapter().declareConfig().getAdapterDescription();
    var properties = adapter.getConfig();
    var order = properties.stream().map(StaticProperty::getInternalName).toList();
    int index = order.indexOf(MsSqlTablePollingConfig.TIE_BREAKERS_KEY);
    properties.remove(index);
    var original = List.copyOf(properties);

    var migration = assertInstanceOf(MsSqlTablePollingMigrationV1.class,
        new MsSqlConnectorsModuleExport().migrators().getFirst());
    migration.migrate(adapter, null);
    assertEquals(order, properties.stream().map(StaticProperty::getInternalName).toList());
    var collection = assertInstanceOf(CollectionStaticProperty.class, properties.get(index));
    assertTrue(collection.getMembers().isEmpty());
    var template = assertInstanceOf(FreeTextStaticProperty.class, collection.getStaticPropertyTemplate());
    assertEquals("tie-breaker-column", template.getInternalName());

    var column = new FreeTextStaticProperty(template);
    column.setValue("event_day");
    collection.getMembers().add(column);
    migration.migrate(adapter, null);
    assertEquals(List.of(column), collection.getMembers());
    assertEquals(collection, properties.remove(index));
    assertEquals(original, properties);
  }
}
