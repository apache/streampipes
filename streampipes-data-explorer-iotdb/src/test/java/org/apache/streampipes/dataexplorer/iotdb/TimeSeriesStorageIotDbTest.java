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

package org.apache.streampipes.dataexplorer.iotdb;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.runtime.EventFactory;
import org.apache.streampipes.model.runtime.SchemaInfo;
import org.apache.streampipes.model.runtime.SourceInfo;
import org.apache.streampipes.test.generator.EventPropertyPrimitiveTestBuilder;
import org.apache.streampipes.test.generator.EventSchemaTestBuilder;
import org.apache.streampipes.vocabulary.XSD;

import org.apache.iotdb.session.pool.SessionPool;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TimeSeriesStorageIotDbTest {

  @Test
  void eventsAreWrittenToTheStorageName() throws Exception {
    var pool = mock(SessionPool.class);
    var sessionProvider = mock(IotDbSessionProvider.class);
    when(sessionProvider.getSessionPool(any())).thenReturn(pool);
    var eventSchema = EventSchemaTestBuilder.create()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create().withRuntimeName("timestamp").build())
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName("value")
            .withRuntimeType(XSD.INTEGER)
            .build())
        .build();
    var measure = new DatasetMetadata("Logical name", "s0::timestamp", eventSchema);
    measure.setStorageName("physical");
    var storage = new TimeSeriesStorageIotDb(measure, new IotDbPropertyConverter(), sessionProvider);

    storage.onEvent(EventFactory.fromMap(
        Map.of("timestamp", 100L, "value", 1),
        new SourceInfo("test-topic", "s0"),
        new SchemaInfo(eventSchema, new ArrayList<>())));

    verify(pool).insertAlignedRecordsOfOneDevice(
        eq("root.streampipes.physical"), anyList(), anyList(), anyList(), anyList());
  }
}
