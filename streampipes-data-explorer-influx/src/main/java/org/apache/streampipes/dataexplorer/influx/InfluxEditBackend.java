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

import org.apache.streampipes.dataexplorer.api.edit.DatasetEditBackend;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowUpdate;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionException;
import org.apache.streampipes.model.dataset.DatasetMetadata;

import org.influxdb.InfluxDB;
import org.influxdb.InfluxDBException;
import org.influxdb.dto.BatchPoints;
import org.influxdb.dto.Point;
import org.influxdb.dto.Query;
import org.influxdb.dto.QueryResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Changes individual points. A point is identified by its timestamp and its complete tag set: writing to an
 * existing identity overwrites only the written fields, and a deletion always names every tag.
 *
 * <p>InfluxDB restrictions this class works around: a deletion cannot filter on field values, reports no affected
 * rows, and silently deletes nothing when its condition contains {@code OR}. Each point is therefore deleted by
 * its own statement.</p>
 */
public final class InfluxEditBackend implements DatasetEditBackend {

  static final int MAX_POINTS_PER_WRITE = 5000;
  static final int MAX_STATEMENTS_PER_REQUEST = 50;

  private final String database;
  private final Supplier<InfluxDB> clients;

  public InfluxEditBackend(String database, Supplier<InfluxDB> clients) {
    this.database = database;
    this.clients = clients;
  }

  @Override
  public void upsertRows(DatasetMetadata dataset, List<DatasetRowUpdate> rows) {
    if (rows.isEmpty()) {
      return;
    }
    try (var client = clients.get()) {
      var fieldTypes = fieldTypes(client, dataset);
      var batch = newBatch();
      int pointsInBatch = 0;
      for (var row : rows) {
        var point = Point.measurement(dataset.getStorageName()).time(row.key().timestamp(), TimeUnit.MILLISECONDS);
        row.key().dimensions().forEach((name, value) -> {
          if (value != null && !value.isEmpty()) {
            point.tag(name, escapeTagValue(value));
          }
        });
        row.values().forEach((name, value) -> addField(point, name, value, fieldTypes.get(name)));
        if (!point.hasFields()) {
          continue;
        }
        batch.point(point.build());
        if (++pointsInBatch >= MAX_POINTS_PER_WRITE) {
          write(client, batch);
          batch = newBatch();
          pointsInBatch = 0;
        }
      }
      if (pointsInBatch > 0) {
        write(client, batch);
      }
    }
  }

  @Override
  public void deleteRows(DatasetMetadata dataset, List<DatasetRowKey> keys) {
    if (keys.isEmpty()) {
      return;
    }
    var statements = keys.stream()
        .map(key -> deleteStatement(dataset, key.dimensions(), key.timestamp(), key.timestamp(), true))
        .toList();
    try (var client = clients.get()) {
      for (int start = 0; start < statements.size(); start += MAX_STATEMENTS_PER_REQUEST) {
        var chunk = statements.subList(start, Math.min(statements.size(), start + MAX_STATEMENTS_PER_REQUEST));
        execute(client, String.join("; ", chunk));
      }
    }
  }

  @Override
  public void deleteRange(DatasetMetadata dataset,
                          Map<String, String> dimensions,
                          long startInclusive,
                          long endInclusive) {
    try (var client = clients.get()) {
      execute(client, deleteStatement(dataset, dimensions, startInclusive, endInclusive, false));
    }
  }

  /**
   * Conditions are joined with AND only. An absent tag is matched by the empty string.
   */
  private String deleteStatement(DatasetMetadata dataset,
                                 Map<String, String> dimensions,
                                 long startInclusive,
                                 long endInclusive,
                                 boolean singlePoint) {
    var statement = new StringBuilder("DELETE FROM ")
        .append(InfluxQueryIdentifiers.quoted(dataset.getStorageName()))
        .append(" WHERE ");
    if (singlePoint) {
      statement.append("time = ").append(startInclusive).append("ms");
    } else {
      statement.append("time >= ").append(startInclusive).append("ms AND time <= ").append(endInclusive).append("ms");
    }
    dimensions.forEach((name, value) -> statement
        .append(" AND ")
        .append(InfluxQueryIdentifiers.quoted(name))
        .append(" = ")
        .append(stringLiteral(value == null ? "" : value)));
    return statement.toString();
  }

  private void addField(Point.Builder point, String name, Object value, String storedType) {
    if (value == null) {
      return;
    }
    try {
      switch (storedType == null ? javaType(value) : storedType) {
        case "integer" -> point.addField(name, toLong(value));
        case "float" -> point.addField(name, toDouble(value));
        case "boolean" -> point.addField(name, toBoolean(value));
        default -> point.addField(name, String.valueOf(value));
      }
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(
          "Value '%s' does not fit the stored type %s of field '%s'".formatted(value, storedType, name));
    }
  }

  private String javaType(Object value) {
    if (value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte) {
      return "integer";
    } else if (value instanceof Number) {
      return "float";
    } else if (value instanceof Boolean) {
      return "boolean";
    }
    return "string";
  }

  private long toLong(Object value) {
    if (value instanceof Number number) {
      double asDouble = number.doubleValue();
      if (asDouble != Math.rint(asDouble) || Double.isInfinite(asDouble)) {
        throw new IllegalArgumentException("Not an integer");
      }
      return number.longValue();
    }
    return Long.parseLong(String.valueOf(value).trim());
  }

  private double toDouble(Object value) {
    return value instanceof Number number ? number.doubleValue() : Double.parseDouble(String.valueOf(value).trim());
  }

  private boolean toBoolean(Object value) {
    if (value instanceof Boolean bool) {
      return bool;
    }
    var text = String.valueOf(value).trim();
    if ("true".equalsIgnoreCase(text)) {
      return true;
    } else if ("false".equalsIgnoreCase(text)) {
      return false;
    }
    throw new IllegalArgumentException("Not a boolean");
  }

  /**
   * The schema of a dataset does not always match the stored type (integers that were first written as floats),
   * and InfluxDB rejects a write with a different type. The stored type is therefore authoritative.
   */
  private Map<String, String> fieldTypes(InfluxDB client, DatasetMetadata dataset) {
    var result = client.query(
        new Query("SHOW FIELD KEYS FROM " + InfluxQueryIdentifiers.quoted(dataset.getStorageName()), database));
    requireNoError(result);
    Map<String, String> types = new HashMap<>();
    if (result.getResults() != null) {
      for (var statement : result.getResults()) {
        if (statement.getSeries() == null) {
          continue;
        }
        for (var series : statement.getSeries()) {
          if (series.getValues() != null) {
            series.getValues().forEach(row -> types.putIfAbsent(String.valueOf(row.get(0)), String.valueOf(row.get(1))));
          }
        }
      }
    }
    return types;
  }

  private BatchPoints.Builder newBatch() {
    return BatchPoints.database(database);
  }

  private void write(InfluxDB client, BatchPoints.Builder batch) {
    try {
      client.write(batch.build());
    } catch (InfluxDBException e) {
      throw new QueryExecutionException("InfluxDB rejected the changed values: " + e.getMessage(), e);
    }
  }

  private void execute(InfluxDB client, String statements) {
    requireNoError(client.query(new Query(statements, database, true)));
  }

  private void requireNoError(QueryResult result) {
    var errors = new ArrayList<String>();
    if (result.hasError()) {
      errors.add(result.getError());
    }
    if (result.getResults() != null) {
      result.getResults().stream().filter(QueryResult.Result::hasError).forEach(r -> errors.add(r.getError()));
    }
    if (!errors.isEmpty()) {
      throw new QueryExecutionException("InfluxDB could not apply the change: " + String.join("; ", errors));
    }
  }

  /** Same escaping as the regular write path, so that a rewritten point keeps its identity. */
  private String escapeTagValue(String value) {
    return value.replace("\r", "\\r").replace("\n", "\\n");
  }

  private String stringLiteral(String value) {
    return "'" + value.replace("\\", "\\\\").replace("'", "\\'") + "'";
  }
}
