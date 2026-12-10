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

package org.apache.streampipes.dataexplorer.influx;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.test.generator.EventPropertyPrimitiveTestBuilder;
import org.apache.streampipes.test.generator.EventSchemaTestBuilder;

import org.influxdb.InfluxDB;
import org.influxdb.dto.Query;
import org.influxdb.dto.QueryResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InfluxQueryBackendTest {

  @Test
  void latestTimestampsQueryTheStorageNameAndAreReturnedById() {
    var series = new QueryResult.Series();
    series.setName("physical");
    series.setValues(List.of(List.of(123L, 1)));
    var statement = new QueryResult.Result();
    statement.setSeries(List.of(series));
    var nativeResult = new QueryResult();
    nativeResult.setResults(List.of(statement));
    var client = mock(InfluxDB.class);
    when(client.query(any(Query.class), eq(TimeUnit.MILLISECONDS))).thenReturn(nativeResult);
    var backend = new InfluxQueryBackend("db", () -> new InfluxQueryConnection(client, () -> { }));

    var latestTimestamps = backend.latestTimestamps(List.of(dataset()));

    assertEquals(Map.of("catalog-id", 123L), latestTimestamps);
    var query = ArgumentCaptor.forClass(Query.class);
    verify(client).query(query.capture(), eq(TimeUnit.MILLISECONDS));
    assertEquals("SELECT LAST(\"value\") FROM /^(physical)$/", query.getValue().getCommand());
  }

  private DatasetMetadata dataset() {
    var dataset = new DatasetMetadata();
    dataset.setElementId("catalog-id");
    dataset.setMeasureName("Logical name");
    dataset.setStorageName("physical");
    dataset.setEventSchema(EventSchemaTestBuilder.create()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create().withRuntimeName("value").build())
        .build());
    return dataset;
  }
}
