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

import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowUpdate;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionException;
import org.apache.streampipes.model.dataset.DatasetMetadata;

import org.influxdb.InfluxDB;
import org.influxdb.InfluxDBException;
import org.influxdb.dto.BatchPoints;
import org.influxdb.dto.Query;
import org.influxdb.dto.QueryResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InfluxEditBackendTest {

  private final InfluxDB client = mock(InfluxDB.class);
  private final InfluxEditBackend backend = new InfluxEditBackend("db", () -> client);

  @Test
  void updateWritesOnlyTheChangedFieldToTheIdentityOfThePoint() {
    storedFieldTypes(Map.of("temp", "float", "state", "string"));
    backend.upsertRows(dataset(), List.of(
        new DatasetRowUpdate(key(1000L, "machine", "m1", "site", null), Map.of("temp", 2))));

    var batch = ArgumentCaptor.forClass(BatchPoints.class);
    verify(client).write(batch.capture());
    assertEquals("db", batch.getValue().getDatabase());
    // An absent dimension is not written as a tag; the stored float type wins over the integer input.
    assertEquals("machine,machine=m1 temp=2.0 1000000000\n", batch.getValue().lineProtocol());
    verify(client).close();
  }

  @Test
  void valuesFollowTheStoredTypeNotTheirJavaType() {
    storedFieldTypes(Map.of("count", "integer", "ok", "boolean", "label", "string"));
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("count", 5.0);
    values.put("ok", "true");
    values.put("label", "a b");
    backend.upsertRows(dataset(), List.of(new DatasetRowUpdate(key(1L), values)));

    var batch = ArgumentCaptor.forClass(BatchPoints.class);
    verify(client).write(batch.capture());
    assertEquals("machine count=5i,label=\"a b\",ok=true 1000000\n", batch.getValue().lineProtocol());
  }

  @Test
  void valueThatDoesNotFitTheStoredTypeIsRejectedBeforeWriting() {
    storedFieldTypes(Map.of("count", "integer"));
    var error = assertThrows(IllegalArgumentException.class, () -> backend.upsertRows(dataset(),
        List.of(new DatasetRowUpdate(key(1L), Map.of("count", 1.5)))));
    assertTrue(error.getMessage().contains("count"));
    verify(client, never()).write(any(BatchPoints.class));
    verify(client).close();
  }

  @Test
  void integerThatWasAlreadyRoundedByReadingItIsNotWrittenBack() {
    storedFieldTypes(Map.of("count", "integer"));
    assertThrows(IllegalArgumentException.class, () -> backend.upsertRows(dataset(),
        List.of(new DatasetRowUpdate(key(1L), Map.of("count", 9007199254740992d)))));
    verify(client, never()).write(any(BatchPoints.class));

    backend.upsertRows(dataset(), List.of(new DatasetRowUpdate(key(1L), Map.of("count", 9007199254740993L))));
    var batch = ArgumentCaptor.forClass(BatchPoints.class);
    verify(client).write(batch.capture());
    assertEquals("machine count=9007199254740993i 1000000\n", batch.getValue().lineProtocol());
  }

  @Test
  void existenceIsCheckedPerPointWithItsFullIdentity() {
    var result = new QueryResult();
    var found = new QueryResult.Result();
    found.setSeries(List.of(new QueryResult.Series()));
    result.setResults(List.of(found, new QueryResult.Result()));
    when(client.query(any(Query.class))).thenReturn(result);
    var stored = key(1000L, "machine", "m1", "site", null);
    var gone = key(2000L, "machine", "m1", "site", "x");

    assertEquals(java.util.Set.of(stored), backend.existingRows(dataset(), List.of(stored, gone)));

    var query = ArgumentCaptor.forClass(Query.class);
    verify(client).query(query.capture());
    assertEquals(
        "SELECT * FROM \"machine\" WHERE time = 1000ms AND \"machine\" = 'm1' AND \"site\" = '' LIMIT 1; "
            + "SELECT * FROM \"machine\" WHERE time = 2000ms AND \"machine\" = 'm1' AND \"site\" = 'x' LIMIT 1",
        query.getValue().getCommand());
    verify(client).close();
  }

  @Test
  void storedTagsAndFieldsThatContradictTheDimensionsOfTheSchemaAreNamed() {
    when(client.query(any(Query.class))).thenAnswer(invocation -> {
      Query query = invocation.getArgument(0);
      return query.getCommand().startsWith("SHOW TAG KEYS")
          ? rows(List.of("machine"), List.of("line"))
          : rows(List.of("temp", "float"), List.of("site", "string"));
    });

    // line is a stored tag that is no dimension; site is a dimension that is stored as a field.
    assertEquals(List.of("line", "site"), backend.identityConflicts(dataset(), List.of("machine", "site", "unused")));
    assertEquals(List.of(), backend.identityConflicts(dataset(), List.of("machine", "line", "unused")));

    var query = ArgumentCaptor.forClass(Query.class);
    verify(client, times(4)).query(query.capture());
    assertEquals("SHOW TAG KEYS FROM \"machine\"", query.getAllValues().getFirst().getCommand());
  }

  @Test
  void incompleteAnswerToTheExistenceCheckIsAnError() {
    when(client.query(any(Query.class))).thenReturn(new QueryResult());
    assertThrows(QueryExecutionException.class, () -> backend.existingRows(dataset(), List.of(key(1L))));
  }

  @Test
  void failedQueryIsReportedAsExecutionFailure() {
    when(client.query(any(Query.class))).thenThrow(new InfluxDBException("connection refused"));
    assertThrows(QueryExecutionException.class, () -> backend.deleteRows(dataset(), List.of(key(1L))));
    assertThrows(QueryExecutionException.class, () -> backend.upsertRows(dataset(),
        List.of(new DatasetRowUpdate(key(1L), Map.of("temp", 1.0)))));
  }

  @Test
  void rejectedWriteIsReportedAsExecutionFailure() {
    storedFieldTypes(Map.of());
    doThrow(new InfluxDBException("field type conflict")).when(client).write(any(BatchPoints.class));
    assertThrows(QueryExecutionException.class, () -> backend.upsertRows(dataset(),
        List.of(new DatasetRowUpdate(key(1L), Map.of("temp", 1.0)))));
    verify(client).close();
  }

  @Test
  void largeUpdatesAreSplitIntoSeveralWrites() {
    storedFieldTypes(Map.of("temp", "float"));
    var rows = new ArrayList<DatasetRowUpdate>();
    for (long i = 0; i < InfluxEditBackend.MAX_POINTS_PER_WRITE + 1; i++) {
      rows.add(new DatasetRowUpdate(key(i), Map.of("temp", 1.0)));
    }
    backend.upsertRows(dataset(), rows);
    verify(client, times(2)).write(any(BatchPoints.class));
  }

  @Test
  void deletionNamesTheTimestampAndEveryDimensionJoinedByAndOnly() {
    when(client.query(any(Query.class))).thenReturn(new QueryResult());
    backend.deleteRows(dataset(), List.of(
        key(1000L, "machine", "it's", "site", null),
        key(2000L, "machine", "a\\b", "site", "x")));

    var query = ArgumentCaptor.forClass(Query.class);
    verify(client).query(query.capture());
    assertEquals(
        "DELETE FROM \"machine\" WHERE time = 1000ms AND \"machine\" = 'it\\'s' AND \"site\" = ''; "
            + "DELETE FROM \"machine\" WHERE time = 2000ms AND \"machine\" = 'a\\\\b' AND \"site\" = 'x'",
        query.getValue().getCommand());
    assertFalse(query.getValue().getCommand().contains(" OR "));
    assertTrue(query.getValue().requiresPost());
    assertEquals("db", query.getValue().getDatabase());
    verify(client).close();
  }

  @Test
  void manyDeletionsAreSentInSeveralRequests() {
    when(client.query(any(Query.class))).thenReturn(new QueryResult());
    var keys = new ArrayList<DatasetRowKey>();
    for (long i = 0; i < InfluxEditBackend.MAX_STATEMENTS_PER_REQUEST * 2 + 1; i++) {
      keys.add(key(i));
    }
    backend.deleteRows(dataset(), keys);
    verify(client, times(3)).query(any(Query.class));
  }

  @Test
  void rangeDeletionUsesInclusiveBoundsAndOnlyTheGivenDimensions() {
    when(client.query(any(Query.class))).thenReturn(new QueryResult());
    backend.deleteByDimensions(dataset(), Map.of("machine", "m1"), 100L, 200L);

    var query = ArgumentCaptor.forClass(Query.class);
    verify(client).query(query.capture());
    assertEquals("DELETE FROM \"machine\" WHERE time >= 100ms AND time <= 200ms AND \"machine\" = 'm1'",
        query.getValue().getCommand());
  }

  @Test
  void failedDeletionStatementIsNotReportedAsSuccess() {
    var result = new QueryResult();
    var failed = new QueryResult.Result();
    failed.setError("fields not supported in WHERE clause during deletion");
    result.setResults(List.of(new QueryResult.Result(), failed));
    when(client.query(any(Query.class))).thenReturn(result);
    assertThrows(QueryExecutionException.class, () -> backend.deleteRows(dataset(), List.of(key(1L))));
    verify(client).close();
  }

  private void storedFieldTypes(Map<String, String> types) {
    var series = new QueryResult.Series();
    List<List<Object>> values = new ArrayList<>();
    types.forEach((name, type) -> values.add(List.of(name, type)));
    series.setValues(values);
    var statement = new QueryResult.Result();
    statement.setSeries(List.of(series));
    var result = new QueryResult();
    result.setResults(List.of(statement));
    when(client.query(any(Query.class))).thenReturn(result);
  }

  @SafeVarargs
  private static QueryResult rows(List<Object>... values) {
    var series = new QueryResult.Series();
    series.setValues(List.of(values));
    var statement = new QueryResult.Result();
    statement.setSeries(List.of(series));
    var result = new QueryResult();
    result.setResults(List.of(statement));
    return result;
  }

  private static DatasetRowKey key(long timestamp, String... dimensions) {
    Map<String, String> values = new LinkedHashMap<>();
    for (int i = 0; i < dimensions.length; i += 2) {
      values.put(dimensions[i], dimensions[i + 1]);
    }
    return new DatasetRowKey(timestamp, values);
  }

  private DatasetMetadata dataset() {
    var dataset = new DatasetMetadata();
    dataset.setMeasureName("Machine data");
    dataset.setStorageName("machine");
    return dataset;
  }
}
