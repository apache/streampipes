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

import org.apache.streampipes.extensions.api.extractor.IDataSinkParameterExtractor;
import org.apache.streampipes.extensions.api.pe.param.IDataSinkParameters;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.schema.EventSchema;

import org.apache.iotdb.isession.ITableSession;
import org.apache.iotdb.isession.SessionDataSet;
import org.apache.iotdb.isession.pool.ITableSessionPool;
import org.apache.iotdb.session.pool.TableSessionPoolBuilder;
import org.apache.tsfile.read.common.Field;
import org.apache.tsfile.read.common.RowRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Writes events through the sink into a running IoTDB 2.x instance.
 * Enabled by setting {@code IOTDB_IT_ENDPOINT} to {@code host:port}.
 */
@EnabledIfEnvironmentVariable(named = "IOTDB_IT_ENDPOINT", matches = ".+")
class IotDbTableSinkIntegrationTest {

  private String endpoint;
  private String database;

  @BeforeEach
  void setUp() throws Exception {
    endpoint = System.getenv("IOTDB_IT_ENDPOINT");
    database = "sp_it_" + System.nanoTime();
    execute("CREATE DATABASE " + database,
        "CREATE TABLE " + database + ".metrics (time TIMESTAMP TIME, device STRING TAG, model STRING ATTRIBUTE, "
            + "temperature DOUBLE FIELD, count INT32 FIELD, total INT64 FIELD, ratio FLOAT FIELD, "
            + "active BOOLEAN FIELD)");
  }

  @AfterEach
  void tearDown() throws Exception {
    execute("DROP DATABASE " + database);
  }

  @Test
  void sink_writesEventsInBatchesAndOnStop() throws Exception {
    var sink = new IotDbTableSink();
    sink.onPipelineStarted(parameters(), null);
    sink.onEvent(event(1_700_000_000_000L, "d1", 21.5, 1));
    sink.onEvent(event(1_700_000_001_000L, "d1", 22.5, 2));
    sink.onEvent(event(1_700_000_002_000L, "d2", 23.5, 3));
    sink.onPipelineStopped();

    var rows = query("SELECT time, device, model, temperature, count, total, ratio, active FROM metrics ORDER BY time");
    assertEquals(3, rows.size());
    long factor = serverTimestampFactor();
    assertEquals(List.of(1_700_000_000_000L * factor, "d1", "m1", 21.5, 1, 10L, 0.5f, true), rows.get(0));
    assertEquals(List.of(1_700_000_002_000L * factor, "d2", "m1", 23.5, 3, 10L, 0.5f, true), rows.get(2));
  }

  private long serverTimestampFactor() {
    ITableSessionPool pool = pool();
    try {
      return IotDbTableWriter.multiplierFor(IotDbTableWriter.detectTimestampPrecision(pool));
    } finally {
      pool.close();
    }
  }

  private IDataSinkParameters parameters() {
    String[] hostPort = endpoint.split(":");
    IDataSinkParameterExtractor extractor = mock(IDataSinkParameterExtractor.class);
    when(extractor.singleValueParameter(IotDbTableSink.HOST_KEY, String.class)).thenReturn(hostPort[0]);
    when(extractor.singleValueParameter(IotDbTableSink.PORT_KEY, Integer.class))
        .thenReturn(Integer.parseInt(hostPort[1]));
    when(extractor.singleValueParameter(IotDbTableSink.USER_KEY, String.class)).thenReturn("root");
    when(extractor.secretValue(IotDbTableSink.PASSWORD_KEY)).thenReturn("root");
    when(extractor.singleValueParameter(IotDbTableSink.DATABASE_KEY, String.class)).thenReturn(database);
    when(extractor.singleValueParameter(IotDbTableSink.TABLE_KEY, String.class)).thenReturn("metrics");
    when(extractor.singleValueParameter(IotDbTableSink.BATCH_SIZE_KEY, Integer.class)).thenReturn(2);
    when(extractor.singleValueParameter(IotDbTableSink.FLUSH_INTERVAL_KEY, Integer.class)).thenReturn(0);
    when(extractor.mappingPropertyValue(IotDbTableSink.TIMESTAMP_MAPPING_KEY)).thenReturn("s0::timestamp");
    when(extractor.mappingPropertyValues(IotDbTableSink.TAG_MAPPING_KEY)).thenReturn(List.of("s0::device"));
    when(extractor.mappingPropertyValues(IotDbTableSink.ATTRIBUTE_MAPPING_KEY)).thenReturn(List.of("s0::model"));

    var stream = new SpDataStream();
    stream.setEventSchema(new EventSchema(new ArrayList<>(IotDbTableSchemaTest.properties())));
    var invocation = new DataSinkInvocation();
    invocation.setInputStreams(List.of(stream));
    IDataSinkParameters parameters = mock(IDataSinkParameters.class);
    when(parameters.extractor()).thenReturn(extractor);
    when(parameters.getModel()).thenReturn(invocation);
    return parameters;
  }

  private Event event(long timestamp, String device, double temperature, int count) {
    Event event = mock(Event.class, RETURNS_DEEP_STUBS);
    when(event.getFieldBySelector("s0::timestamp").getRawValue()).thenReturn(timestamp);
    when(event.getFieldBySelector("s0::timestamp").getAsPrimitive().getAsLong()).thenReturn(timestamp);
    when(event.getRaw()).thenReturn(Map.of(
        "timestamp", timestamp, "device", device, "model", "m1", "temperature", temperature,
        "count", count, "total", 10L, "ratio", 0.5f, "active", true));
    return event;
  }

  private ITableSessionPool pool() {
    return new TableSessionPoolBuilder().nodeUrls(List.of(endpoint)).user("root").password("root").maxSize(1).build();
  }

  private void execute(String... statements) throws Exception {
    ITableSessionPool pool = pool();
    try (ITableSession session = pool.getSession()) {
      for (String statement : statements) {
        session.executeNonQueryStatement(statement);
      }
    } finally {
      pool.close();
    }
  }

  private List<List<Object>> query(String sql) throws Exception {
    ITableSessionPool pool = pool();
    var rows = new ArrayList<List<Object>>();
    try (ITableSession session = pool.getSession()) {
      session.executeNonQueryStatement("USE " + database);
      try (SessionDataSet dataSet = session.executeQueryStatement(sql)) {
        while (dataSet.hasNext()) {
          RowRecord record = dataSet.next();
          var row = new ArrayList<Object>();
          for (Field field : record.getFields()) {
            Object value = field.getDataType() == null ? null : field.getObjectValue(field.getDataType());
            row.add(value instanceof org.apache.tsfile.utils.Binary b ? b.toString() : value);
          }
          rows.add(row);
        }
      }
    } finally {
      pool.close();
    }
    return rows;
  }
}
