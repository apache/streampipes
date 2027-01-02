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
import org.apache.tsfile.enums.ColumnCategory;
import org.apache.tsfile.enums.TSDataType;
import org.apache.tsfile.read.common.Field;
import org.apache.tsfile.read.common.RowRecord;
import org.apache.tsfile.write.record.Tablet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Buffers events in a table model {@link Tablet} and writes them to IoTDB in batches.
 *
 * <p>A session is borrowed from the pool for every write and returned afterwards.
 * Timestamps are expected in milliseconds and are converted to the timestamp precision of the
 * IoTDB server.</p>
 */
public class IotDbTableWriter implements AutoCloseable {

  private static final Logger LOG = LoggerFactory.getLogger(IotDbTableWriter.class);

  private final ITableSessionPool sessionPool;
  private final IotDbTableSchema schema;
  private final Tablet tablet;
  private final int batchSize;
  private final long timestampMultiplier;

  public IotDbTableWriter(ITableSessionPool sessionPool,
                          IotDbTableSchema schema,
                          String table,
                          int batchSize) {
    if (batchSize < 1) {
      throw new SpRuntimeException("Batch size must be at least 1");
    }
    this.sessionPool = sessionPool;
    this.schema = schema;
    this.batchSize = batchSize;
    this.timestampMultiplier = multiplierFor(detectTimestampPrecision(sessionPool));

    var names = new ArrayList<String>();
    var types = new ArrayList<TSDataType>();
    var categories = new ArrayList<ColumnCategory>();
    for (IotDbTableColumn column : schema.getColumns()) {
      names.add(column.name());
      types.add(column.dataType());
      categories.add(column.category());
    }
    this.tablet = new Tablet(table, names, types, categories, batchSize);
  }

  /**
   * Adds one row to the current batch and writes the batch once it is full.
   *
   * @param timestampMillis the event timestamp in milliseconds
   * @param values          the event values keyed by property runtime name
   */
  public synchronized void write(long timestampMillis, Map<String, Object> values) {
    int row = tablet.getRowSize();
    var columns = schema.getColumns();
    var converted = new Object[columns.size()];
    for (int i = 0; i < columns.size(); i++) {
      IotDbTableColumn column = columns.get(i);
      converted[i] = convert(column, values.get(column.name()));
    }
    tablet.addTimestamp(row, Math.multiplyExact(timestampMillis, timestampMultiplier));
    for (int i = 0; i < columns.size(); i++) {
      tablet.addValue(columns.get(i).name(), row, converted[i]);
    }
    if (tablet.getRowSize() >= batchSize) {
      flush();
    }
  }

  /**
   * Writes all buffered rows. Rows of a failed batch are discarded so that the buffer does not
   * grow without bounds while IoTDB is unavailable.
   */
  public synchronized void flush() {
    int rows = tablet.getRowSize();
    if (rows == 0) {
      return;
    }
    try (ITableSession session = sessionPool.getSession()) {
      session.insert(tablet);
    } catch (Exception e) {
      throw new SpRuntimeException("Failed to write %d rows to IoTDB: %s".formatted(rows, e.getMessage()), e);
    } finally {
      tablet.reset();
    }
  }

  public synchronized int bufferedRows() {
    return tablet.getRowSize();
  }

  long getTimestampMultiplier() {
    return timestampMultiplier;
  }

  @Override
  public synchronized void close() {
    try {
      flush();
    } finally {
      sessionPool.close();
    }
  }

  static Object convert(IotDbTableColumn column, Object value) {
    if (value == null) {
      return null;
    }
    try {
      return switch (column.dataType()) {
        case STRING -> String.valueOf(value);
        case BOOLEAN -> toBoolean(value);
        case INT32 -> value instanceof Number n ? Math.toIntExact(toLong(n)) : Integer.parseInt(value.toString());
        case INT64 -> value instanceof Number n ? toLong(n) : Long.parseLong(value.toString());
        case FLOAT -> value instanceof Number n ? n.floatValue() : Float.parseFloat(value.toString());
        case DOUBLE -> value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString());
        default -> throw new IllegalArgumentException("Unsupported type " + column.dataType());
      };
    } catch (RuntimeException e) {
      throw new SpRuntimeException(
          "Value '%s' of property '%s' cannot be converted to %s".formatted(value, column.name(), column.dataType()),
          e);
    }
  }

  private static long toLong(Number number) {
    if (number instanceof Long || number instanceof Integer || number instanceof Short || number instanceof Byte) {
      return number.longValue();
    }
    return new BigDecimal(number.toString()).longValueExact();
  }

  private static Boolean toBoolean(Object value) {
    if (value instanceof Boolean b) {
      return b;
    }
    String text = value.toString().trim().toLowerCase(Locale.ROOT);
    if ("true".equals(text) || "false".equals(text)) {
      return Boolean.valueOf(text);
    }
    throw new IllegalArgumentException("not a boolean");
  }

  static String detectTimestampPrecision(ITableSessionPool sessionPool) {
    try (ITableSession session = sessionPool.getSession();
         SessionDataSet dataSet = session.executeQueryStatement("SHOW VARIABLES")) {
      while (dataSet.hasNext()) {
        RowRecord record = dataSet.next();
        List<Field> fields = record.getFields();
        if (fields.size() >= 2 && "TimestampPrecision".equals(fields.get(0).getStringValue())) {
          return fields.get(1).getStringValue();
        }
      }
    } catch (Exception e) {
      LOG.warn("Could not read the IoTDB timestamp precision, assuming milliseconds: {}", e.getMessage());
    }
    return "ms";
  }

  static long multiplierFor(String precision) {
    return switch (precision == null ? "ms" : precision.trim().toLowerCase(Locale.ROOT)) {
      case "ms" -> 1L;
      case "us" -> 1_000L;
      case "ns" -> 1_000_000L;
      default -> throw new SpRuntimeException("Unsupported IoTDB timestamp precision: " + precision);
    };
  }
}
