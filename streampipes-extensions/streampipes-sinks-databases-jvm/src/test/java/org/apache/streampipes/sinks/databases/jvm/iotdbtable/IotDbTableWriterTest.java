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

import org.apache.iotdb.isession.ITableSession;
import org.apache.iotdb.isession.SessionDataSet;
import org.apache.iotdb.isession.pool.ITableSessionPool;
import org.apache.iotdb.rpc.IoTDBConnectionException;
import org.apache.tsfile.enums.ColumnCategory;
import org.apache.tsfile.utils.Binary;
import org.apache.tsfile.write.record.Tablet;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IotDbTableWriterTest {

  /** Captures inserted rows; precision lookup fails so milliseconds are assumed. */
  static class FakeSession implements ITableSession {
    final List<List<Object>> rows = new ArrayList<>();
    final List<Long> timestamps = new ArrayList<>();
    final List<String> tables = new ArrayList<>();
    final List<List<ColumnCategory>> categories = new ArrayList<>();
    IoTDBConnectionException insertFailure;
    int closed;

    @Override
    public void insert(Tablet tablet) throws IoTDBConnectionException {
      if (insertFailure != null) {
        throw insertFailure;
      }
      tables.add(tablet.getTableName());
      categories.add(List.copyOf(tablet.getColumnTypes()));
      for (int row = 0; row < tablet.getRowSize(); row++) {
        timestamps.add(tablet.getTimestamp(row));
        var values = new ArrayList<Object>();
        for (int column = 0; column < tablet.getSchemas().size(); column++) {
          Object value = tablet.isNull(row, column) ? null : tablet.getValue(row, column);
          values.add(value instanceof Binary b ? b.getStringValue(StandardCharsets.UTF_8) : value);
        }
        rows.add(values);
      }
    }

    @Override
    public void executeNonQueryStatement(String sql) {
    }

    @Override
    public SessionDataSet executeQueryStatement(String sql) throws IoTDBConnectionException {
      throw new IoTDBConnectionException("not supported in test");
    }

    @Override
    public SessionDataSet executeQueryStatement(String sql, long timeoutInMs) throws IoTDBConnectionException {
      return executeQueryStatement(sql);
    }

    @Override
    public void close() {
      closed++;
    }
  }

  static class FakePool implements ITableSessionPool {
    final FakeSession session = new FakeSession();
    int borrowed;
    boolean closed;

    @Override
    public ITableSession getSession() {
      borrowed++;
      return session;
    }

    @Override
    public void close() {
      closed = true;
    }
  }

  private static IotDbTableSchema schema() {
    return IotDbTableSchema.from(IotDbTableSchemaTest.properties(), "timestamp", List.of("device"), List.of("model"));
  }

  private static Map<String, Object> event(long ts, String device, Object temperature) {
    var values = new HashMap<String, Object>();
    values.put("timestamp", ts);
    values.put("device", device);
    values.put("model", "m1");
    values.put("temperature", temperature);
    values.put("count", 3);
    values.put("total", 4L);
    values.put("ratio", 0.5f);
    values.put("active", true);
    return values;
  }

  @Test
  void write_flushesWhenBatchIsFullAndReturnsSessions() {
    var pool = new FakePool();
    var writer = new IotDbTableWriter(pool, schema(), "metrics", 2);

    writer.write(1L, event(1L, "d1", 1.5));
    assertTrue(pool.session.rows.isEmpty());
    writer.write(2L, event(2L, "d2", 2.5));

    assertEquals(2, pool.session.rows.size());
    assertEquals(List.of("metrics"), pool.session.tables);
    assertEquals(List.of(1L, 2L), pool.session.timestamps);
    assertEquals(List.of("d1", "m1", 1.5, 3, 4L, 0.5f, true), pool.session.rows.get(0));
    assertEquals(List.of(ColumnCategory.TAG, ColumnCategory.ATTRIBUTE, ColumnCategory.FIELD, ColumnCategory.FIELD,
        ColumnCategory.FIELD, ColumnCategory.FIELD, ColumnCategory.FIELD), pool.session.categories.get(0));
    assertEquals(0, writer.bufferedRows());
    assertEquals(pool.borrowed, pool.session.closed);
  }

  @Test
  void close_flushesRemainingRowsAndClosesPool() {
    var pool = new FakePool();
    var writer = new IotDbTableWriter(pool, schema(), "metrics", 10);
    writer.write(1L, event(1L, "d1", null));

    writer.close();

    assertEquals(1, pool.session.rows.size());
    assertNull(pool.session.rows.get(0).get(2));
    assertTrue(pool.closed);
  }

  @Test
  void write_convertsStringValues() {
    var pool = new FakePool();
    var writer = new IotDbTableWriter(pool, schema(), "metrics", 1);
    var values = event(1L, "d1", "21.5");
    values.put("count", "7");
    values.put("active", "false");

    writer.write(1L, values);

    assertEquals(List.of("d1", "m1", 21.5, 7, 4L, 0.5f, false), pool.session.rows.get(0));
  }

  @Test
  void write_invalidValueDropsEventWithoutCorruptingBatch() {
    var pool = new FakePool();
    var writer = new IotDbTableWriter(pool, schema(), "metrics", 10);

    assertThrows(SpRuntimeException.class, () -> writer.write(1L, event(1L, "d1", "not-a-number")));
    assertEquals(0, writer.bufferedRows());

    writer.write(2L, event(2L, "d1", 1.0));
    writer.flush();
    assertEquals(List.of(2L), pool.session.timestamps);
  }

  @Test
  void flush_failureDiscardsBatchAndReportsError() {
    var pool = new FakePool();
    pool.session.insertFailure = new IoTDBConnectionException("down");
    var writer = new IotDbTableWriter(pool, schema(), "metrics", 10);
    writer.write(1L, event(1L, "d1", 1.0));

    var error = assertThrows(SpRuntimeException.class, writer::flush);

    assertTrue(error.getMessage().contains("down"));
    assertEquals(0, writer.bufferedRows());
    assertEquals(pool.borrowed, pool.session.closed);
  }

  @Test
  void multiplierFor_supportsServerPrecisions() {
    assertEquals(1L, IotDbTableWriter.multiplierFor("ms"));
    assertEquals(1_000L, IotDbTableWriter.multiplierFor("us"));
    assertEquals(1_000_000L, IotDbTableWriter.multiplierFor("ns"));
    assertThrows(SpRuntimeException.class, () -> IotDbTableWriter.multiplierFor("s"));
  }

  @Test
  void constructor_fallsBackToMillisecondsWhenPrecisionIsUnavailable() {
    var writer = new IotDbTableWriter(new FakePool(), schema(), "metrics", 1);

    assertEquals(1L, writer.getTimestampMultiplier());
  }
}
