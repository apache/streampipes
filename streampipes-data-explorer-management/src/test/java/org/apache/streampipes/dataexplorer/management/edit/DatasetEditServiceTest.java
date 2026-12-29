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

package org.apache.streampipes.dataexplorer.management.edit;

import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.api.edit.DatasetEditBackend;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowUpdate;
import org.apache.streampipes.dataexplorer.api.query.DatasetAdministrationBackend;
import org.apache.streampipes.dataexplorer.api.query.DatasetQueryBackend;
import org.apache.streampipes.dataexplorer.api.query.DatasetQueryCursor;
import org.apache.streampipes.dataexplorer.api.query.QueryBatch;
import org.apache.streampipes.dataexplorer.api.query.QuerySpec;
import org.apache.streampipes.dataexplorer.influx.InfluxQueryCompiler;
import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.vocabulary.XSD;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DatasetEditServiceTest {

  private final DatasetQueryBackend queryBackend = mock(DatasetQueryBackend.class,
      org.mockito.Mockito.CALLS_REAL_METHODS);
  private final DatasetAdministrationBackend administration = mock(DatasetAdministrationBackend.class);
  private final DatasetEditBackend editBackend = mock(DatasetEditBackend.class);
  private final DatasetMetadata dataset = dataset();
  private final List<QuerySpec> queries = new ArrayList<>();
  private DatasetEditService service;

  @BeforeEach
  void setUp() {
    when(queryBackend.capabilities()).thenReturn(new InfluxQueryCompiler("db").capabilities());
    var queryService = new DatasetQueryService(mock(IDatasetMetadataManagement.class), queryBackend);
    service = new DatasetEditService(queryService, administration, Optional.of(editBackend));
    when(editBackend.existingRows(eq(dataset), anyList()))
        .thenAnswer(invocation -> new HashSet<DatasetRowKey>(invocation.getArgument(1)));
  }

  @Test
  void updateConvertsValuesToTheSchemaTypeAndCompletesTheKey() {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("temp", "21.5");
    values.put("count", 3.0);
    values.put("state", "idle");
    assertEquals(new DatasetChangedRows(1, false), service.updateRows(dataset,
        List.of(new DatasetRowUpdate(new DatasetRowKey(1000L, Map.of()), values)), false));

    var update = capturedUpserts().getFirst();
    assertEquals(21.5, update.values().get("temp"));
    assertEquals(3L, update.values().get("count"));
    assertEquals("idle", update.values().get("state"));
    assertTrue(update.key().dimensions().containsKey("machine"));
    assertNull(update.key().dimensions().get("machine"));
  }

  @Test
  void updateOfAnEventThatDoesNotExistAnyMoreWritesNothing() {
    var stored = new DatasetRowKey(1000L, Map.of("machine", "m1"));
    var gone = new DatasetRowKey(2000L, Map.of("machine", "m1"));
    when(editBackend.existingRows(eq(dataset), anyList())).thenReturn(java.util.Set.of(stored));

    var error = assertThrows(IllegalArgumentException.class, () -> service.updateRows(dataset, List.of(
        new DatasetRowUpdate(stored, Map.of("temp", 1.0)), new DatasetRowUpdate(gone, Map.of("temp", 2.0))), false));

    assertTrue(error.getMessage().startsWith("1 of the changed events"));
    verify(editBackend, never()).upsertRows(any(), anyList());
  }

  @Test
  void storageThatIdentifiesEventsDifferentlyThanTheSchemaIsOnlyChangedOnExplicitRequest() {
    when(editBackend.identityConflicts(dataset, List.of("machine"))).thenReturn(List.of("line"));
    var key = new DatasetRowKey(1000L, Map.of("machine", "m1"));
    var updates = List.of(new DatasetRowUpdate(key, Map.of("temp", 1.0)));
    var replacement = new DatasetReplaceRequest("state", "a", "b", false, true, null, null);

    assertEquals(List.of("line"), service.capabilities(dataset).storageMismatches());
    var error = assertThrows(IllegalArgumentException.class, () -> service.updateRows(dataset, updates, false));
    assertTrue(error.getMessage().contains("line"));
    assertTrue(error.getMessage().contains("ignoreStorageMismatch=true"));
    assertThrows(IllegalArgumentException.class, () -> service.deleteRows(dataset, List.of(key), false));
    assertThrows(IllegalArgumentException.class, () -> service.replace(dataset, replacement, false));
    verify(editBackend, never()).upsertRows(any(), anyList());
    verify(editBackend, never()).deleteRows(any(), anyList());
    assertTrue(queries.isEmpty());

    assertEquals(new DatasetChangedRows(1, true), service.updateRows(dataset, updates, true));
    assertEquals(new DatasetChangedRows(1, true), service.deleteRows(dataset, List.of(key), true));
    verify(editBackend).upsertRows(eq(dataset), anyList());
    verify(editBackend).deleteRows(eq(dataset), anyList());
  }

  @Test
  void propertyWhoseNameOnlyEndsLikeTheTimestampIsAnOrdinaryColumn() {
    dataset.getEventSchema().getEventProperties().add(property("stamp", XSD.STRING.toString(), false));

    update("stamp", "approved");

    assertEquals(Map.of("stamp", "approved"), capturedUpserts().getFirst().values());
    assertThrows(IllegalArgumentException.class, () -> update("timestamp", 5));
  }

  @Test
  void updateRejectsColumnsThatIdentifyTheRowOrDoNotExist() {
    assertThrows(IllegalArgumentException.class, () -> update("machine", "m2"));
    assertThrows(IllegalArgumentException.class, () -> update("timestamp", 5));
    assertThrows(IllegalArgumentException.class, () -> update("unknown", 5));
    verifyNoInteractions(editBackend);
  }

  @Test
  void updateRejectsValuesOfTheWrongType() {
    assertThrows(IllegalArgumentException.class, () -> update("temp", "warm"));
    assertThrows(IllegalArgumentException.class, () -> update("count", 1.5));
    assertThrows(IllegalArgumentException.class, () -> update("temp", ""));
    assertThrows(IllegalArgumentException.class, () -> update("state", 5));
    verifyNoInteractions(editBackend);
  }

  @Test
  void requestSizeIsLimited() {
    var keys = new ArrayList<DatasetRowKey>();
    for (long i = 0; i <= DatasetEditService.MAX_ROWS_PER_REQUEST; i++) {
      keys.add(new DatasetRowKey(i, Map.of()));
    }
    assertThrows(IllegalArgumentException.class, () -> service.deleteRows(dataset, keys, false));
    assertThrows(IllegalArgumentException.class, () -> service.deleteRows(dataset, List.of(), false));
    verifyNoInteractions(editBackend);
  }

  @Test
  void deletionAlwaysNamesEveryDimension() {
    service.deleteRows(dataset, List.of(new DatasetRowKey(1000L, Map.of()),
        new DatasetRowKey(2000L, Map.of("machine", "m1"))), false);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<DatasetRowKey>> keys = ArgumentCaptor.forClass(List.class);
    verify(editBackend).deleteRows(eq(dataset), keys.capture());
    assertTrue(keys.getValue().get(0).dimensions().containsKey("machine"));
    assertNull(keys.getValue().get(0).dimensions().get("machine"));
    assertEquals("m1", keys.getValue().get(1).dimensions().get("machine"));
    assertThrows(IllegalArgumentException.class,
        () -> service.deleteRows(dataset, List.of(new DatasetRowKey(1L, Map.of("site", "x"))), false));
  }

  @Test
  void storageWithoutEditSupportIsReportedAndRejected() {
    var unsupported = new DatasetEditService(new DatasetQueryService(mock(IDatasetMetadataManagement.class),
        queryBackend), administration, Optional.empty());
    assertFalse(unsupported.capabilities(dataset).supported());
    assertTrue(unsupported.capabilities(dataset).storageMismatches().isEmpty());
    assertTrue(service.capabilities(dataset).supported());
    assertThrows(UnsupportedOperationException.class,
        () -> unsupported.deleteRows(dataset, List.of(new DatasetRowKey(1L, Map.of())), false));
  }

  @Test
  void replaceInMeasurementColumnWritesBackOnlyTheChangedColumn() {
    answerQueries(spec -> List.of(new QueryBatch(List.of("time", "state", "machine"), Map.of(), List.of(
        Arrays.asList(1000L, "Error_E42", "m1"),
        Arrays.asList(2000L, "error_e42 again", null),
        Arrays.asList(3000L, null, "m1")))));

    var result = service.replace(dataset, new DatasetReplaceRequest("state", "E42", "E43", false, false, 10L, 20L), false);

    assertEquals(2, result.changedRows());
    var updates = capturedUpserts();
    assertEquals(Map.of("state", "Error_E43"), updates.get(0).values());
    assertEquals(new DatasetRowKey(1000L, Map.of("machine", "m1")), updates.get(0).key());
    assertEquals(Map.of("state", "error_E43 again"), updates.get(1).values());
    assertNull(updates.get(1).key().dimensions().get("machine"));
    verify(editBackend, never()).deleteByDimensions(any(), any(), anyLong(), anyLong());
    verify(editBackend, never()).deleteRows(any(), anyList());

    var predicates = queries.getFirst().predicates();
    assertTrue(predicates.contains(new QuerySpec.TimestampComparison(QuerySpec.Operator.GE, 10L)));
    assertTrue(predicates.contains(new QuerySpec.TimestampComparison(QuerySpec.Operator.LE, 20L)));
    assertTrue(predicates.contains(new QuerySpec.Comparison("state", QuerySpec.Operator.MATCH,
        new QuerySpec.Literal("(?i)E42"))));
  }

  @Test
  void searchTextIsMatchedLiterallyNotAsExpression() {
    answerQueries(spec -> List.of(new QueryBatch(List.of("time", "state", "machine"), Map.of(), List.of(
        Arrays.asList(1000L, "a.b", "m1"), Arrays.asList(2000L, "axb", "m1")))));

    var result = service.replace(dataset, new DatasetReplaceRequest("state", "a.b", "$1", false, true, null, null), false);

    assertEquals(1, result.changedRows());
    assertEquals(Map.of("state", "$1"), capturedUpserts().getFirst().values());
    assertTrue(queries.getFirst().predicates().contains(new QuerySpec.Comparison("state", QuerySpec.Operator.MATCH,
        new QuerySpec.Literal("a\\.b"))));
  }

  @Test
  void wholeValueReplacementUsesEqualityAndLeavesPartialMatchesAlone() {
    answerQueries(spec -> List.of(new QueryBatch(List.of("time", "state", "machine"), Map.of(), List.of(
        Arrays.asList(1000L, "run", "m1"), Arrays.asList(2000L, "running", "m1")))));

    assertEquals(1, service.replace(dataset,
        new DatasetReplaceRequest("state", "run", "active", true, true, null, null), false).changedRows());
    assertTrue(queries.getFirst().predicates().contains(new QuerySpec.Comparison("state", QuerySpec.Operator.EQ,
        new QuerySpec.Literal("run"))));
  }

  @Test
  void replaceIsLimitedToTextColumns() {
    assertThrows(IllegalArgumentException.class, () -> service.replace(dataset,
        new DatasetReplaceRequest("temp", "1", "2", false, true, null, null), false));
    assertThrows(IllegalArgumentException.class, () -> service.replace(dataset,
        new DatasetReplaceRequest("state", "", "2", false, true, null, null), false));
    assertThrows(IllegalArgumentException.class, () -> service.replace(dataset,
        new DatasetReplaceRequest("state", "a", "b", false, true, 5L, 1L), false));
    verifyNoInteractions(editBackend);
  }

  @Test
  void dimensionReplacementRewritesEventsBeforeRemovingTheOldOnesAndHandlesChainsTargetFirst() {
    when(administration.dimensionValues(dataset, List.of("machine")))
        .thenReturn(Map.of("machine", List.of("m1", "m10", "other")));
    answerQueries(spec -> {
      var source = spec.predicates().stream()
          .filter(QuerySpec.Comparison.class::isInstance).map(QuerySpec.Comparison.class::cast)
          .findFirst().orElseThrow().value().value();
      return "m1".equals(source)
          ? List.of(new QueryBatch(List.of("time", "state", "temp", "count", "machine"), Map.of(), List.of(
              Arrays.asList(100L, "run", 1.5, null, "m1"), Arrays.asList(300L, "stop", 2.5, 4.0, "m1"))))
          : List.of(new QueryBatch(List.of("time", "state", "temp", "count", "machine"), Map.of(), List.of(
              Arrays.asList(200L, "idle", 9.0, 1.0, "m10"))));
    });

    var result = service.replace(dataset, new DatasetReplaceRequest("machine", "m1", "m10", false, true, null, null), false);

    assertEquals(3, result.changedRows());
    var order = inOrder(editBackend);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<DatasetRowUpdate>> rows = ArgumentCaptor.forClass(List.class);
    order.verify(editBackend).upsertRows(eq(dataset), rows.capture());
    order.verify(editBackend).deleteByDimensions(dataset, Map.of("machine", "m10"), 200L, 200L);
    order.verify(editBackend).upsertRows(eq(dataset), rows.capture());
    order.verify(editBackend).deleteByDimensions(dataset, Map.of("machine", "m1"), 100L, 300L);

    var first = rows.getAllValues().get(0).getFirst();
    assertEquals("m100", first.key().dimensions().get("machine"));
    var moved = rows.getAllValues().get(1);
    assertEquals("m10", moved.get(0).key().dimensions().get("machine"));
    assertEquals(100L, moved.get(0).key().timestamp());
    // Absent values are not written; all stored values of the event are carried over.
    assertEquals(Map.of("state", "run", "temp", 1.5), moved.get(0).values());
    assertEquals(Map.of("state", "stop", "temp", 2.5, "count", 4.0), moved.get(1).values());
  }

  @Test
  void dimensionReplacementCarriesOverStoredPropertiesThatTheSchemaDoesNotList() {
    when(administration.dimensionValues(dataset, List.of("machine"))).thenReturn(Map.of("machine", List.of("m1")));
    answerQueries(spec -> isAggregation(spec)
        ? List.of(new QueryBatch(List.of("time", "max", "min"), Map.of(), List.of(Arrays.asList(0L, 4.0, 1.0))))
        : List.of(new QueryBatch(List.of("time", "legacy", "machine", "state"), Map.of(), List.of(
            Arrays.asList(100L, "kept", "m1", "run"), Arrays.asList(200L, "only legacy", "m1", null)))));

    var result = service.replace(dataset, new DatasetReplaceRequest("machine", "m1", "m2", true, true, null, null), false);

    assertEquals(2, result.changedRows());
    assertEquals(List.of("*"), queries.getLast().projections().stream().map(QuerySpec.Projection::field).toList());
    var moved = capturedUpserts();
    assertEquals(Map.of("legacy", "kept", "state", "run"), moved.get(0).values());
    assertEquals(Map.of("legacy", "only legacy"), moved.get(1).values());
    verify(editBackend).deleteByDimensions(dataset, Map.of("machine", "m1"), 100L, 200L);
  }

  @Test
  void dimensionReplacementKeepsEventsThatHaveNoValueToCarryOver() {
    when(administration.dimensionValues(dataset, List.of("machine"))).thenReturn(Map.of("machine", List.of("m1")));
    answerQueries(spec -> isAggregation(spec)
        ? List.of(new QueryBatch(List.of("time", "max", "min"), Map.of(), List.of(Arrays.asList(0L, 4.0, 1.0))))
        : List.of(new QueryBatch(List.of("time", "machine", "state"), Map.of(), List.of(
            Arrays.asList(50L, "m1", null), Arrays.asList(100L, "m1", "run"), Arrays.asList(200L, "m1", null),
            Arrays.asList(300L, "m1", "stop")))));

    var result = service.replace(dataset, new DatasetReplaceRequest("machine", "m1", "m2", true, true, null, null), false);

    assertEquals(2, result.changedRows());
    assertEquals(2, capturedUpserts().size());
    verify(editBackend).deleteByDimensions(dataset, Map.of("machine", "m1"), 100L, 199L);
    verify(editBackend).deleteByDimensions(dataset, Map.of("machine", "m1"), 201L, 300L);
    verify(editBackend, times(2)).deleteByDimensions(any(), any(), anyLong(), anyLong());
  }

  @Test
  void dimensionReplacementIsRefusedBeforeWritingWhenAnIntegerWouldBeRounded() {
    when(administration.dimensionValues(dataset, List.of("machine")))
        .thenReturn(Map.of("machine", List.of("m1", "m2")));
    answerQueries(spec -> {
      boolean second = spec.predicates().contains(new QuerySpec.Comparison("machine", QuerySpec.Operator.EQ,
          new QuerySpec.Literal("m2")));
      return List.of(new QueryBatch(List.of("time", "max", "min"), Map.of(),
          List.of(Arrays.asList(0L, second ? 9007199254740993d : 5.0, 1.0))));
    });

    var error = assertThrows(IllegalArgumentException.class, () -> service.replace(dataset,
        new DatasetReplaceRequest("machine", "m", "press-", false, true, null, null), false));

    assertTrue(error.getMessage().contains("'m2'"));
    assertTrue(queries.stream().allMatch(DatasetEditServiceTest::isAggregation));
    verify(editBackend, never()).upsertRows(any(), anyList());
    verify(editBackend, never()).deleteByDimensions(any(), any(), anyLong(), anyLong());
  }

  @Test
  void dimensionValueWithoutEventsInTheTimeRangeIsNotDeleted() {
    when(administration.dimensionValues(dataset, List.of("machine"))).thenReturn(Map.of("machine", List.of("m1")));
    answerQueries(spec -> List.of());

    assertEquals(0, service.replace(dataset,
        new DatasetReplaceRequest("machine", "m1", "x", true, true, 1L, 2L), false).changedRows());
    verify(editBackend, never()).upsertRows(any(), anyList());
    verify(editBackend, never()).deleteByDimensions(any(), any(), anyLong(), anyLong());
  }

  @Test
  void swappingExistingValuesIsRejected() {
    Map<String, String> cycle = new LinkedHashMap<>();
    cycle.put("a", "b");
    cycle.put("b", "a");
    assertThrows(IllegalArgumentException.class, () -> DatasetEditService.processingOrder(cycle));

    Map<String, String> chain = new LinkedHashMap<>();
    chain.put("a", "b");
    chain.put("c", "d");
    chain.put("b", "c");
    assertEquals(List.of("c", "b", "a"), DatasetEditService.processingOrder(chain));
  }

  @Test
  void previewOfMeasurementColumnCountsAndShowsExamplesWithoutChangingData() {
    answerQueries(spec -> spec.projections().getFirst().aggregation().isPresent()
        ? List.of(new QueryBatch(List.of("time", "count"), Map.of(), List.of(Arrays.asList(0L, 42.0))))
        : List.of(new QueryBatch(List.of("time", "state"), Map.of(), List.of(Arrays.asList(1000L, "E42")))));

    var preview = service.previewReplace(dataset,
        new DatasetReplaceRequest("state", "E42", "E43", false, true, null, null));

    assertEquals(42, preview.matches());
    assertFalse(preview.dimensionColumn());
    assertEquals(List.of(new DatasetReplaceSample(1000L, "E42", "E43", null)), preview.samples());
    verifyNoInteractions(editBackend);
  }

  @Test
  void previewOfDimensionColumnWarnsWhenEventsWouldBeMergedIntoAnExistingValue() {
    when(administration.dimensionValues(dataset, List.of("machine")))
        .thenReturn(Map.of("machine", List.of("m1", "m2", "empty")));
    answerQueries(spec -> List.of(
        new QueryBatch(List.of("time", "count"), Map.of("machine", "m1"), List.of(Arrays.asList(0L, 7.0))),
        new QueryBatch(List.of("time", "count"), Map.of("machine", "m2"), List.of(Arrays.asList(0L, 3.0)))));

    var merging = service.previewReplace(dataset,
        new DatasetReplaceRequest("machine", "m1", "m2", true, true, null, null));
    assertEquals(7, merging.matches());
    assertTrue(merging.dimensionColumn());
    assertTrue(merging.mergesIntoExistingValues());
    assertEquals(List.of(new DatasetReplaceSample(null, "m1", "m2", 7L)), merging.samples());

    var renaming = service.previewReplace(dataset,
        new DatasetReplaceRequest("machine", "m", "press-", false, true, null, null));
    assertEquals(10, renaming.matches());
    assertFalse(renaming.mergesIntoExistingValues());
    assertEquals(2, renaming.samples().size());
    verifyNoInteractions(editBackend);
  }

  @Test
  void previewOfDimensionColumnCountsEventsByTheirBestFilledColumn() {
    when(administration.dimensionValues(dataset, List.of("machine"))).thenReturn(Map.of("machine", List.of("m1")));
    // No event of m1 has a state, the first measurement column of the schema.
    answerQueries(spec -> List.of(new QueryBatch(List.of("time", "count", "count_1", "count_2"),
        Map.of("machine", "m1"), List.of(Arrays.asList(0L, 0.0, 5.0, 3.0)))));

    var preview = service.previewReplace(dataset,
        new DatasetReplaceRequest("machine", "m1", "m2", true, true, null, null));

    assertEquals(5, preview.matches());
    assertEquals(List.of("state", "temp", "count"),
        queries.getFirst().projections().stream().map(QuerySpec.Projection::field).toList());
  }

  private static boolean isAggregation(QuerySpec spec) {
    return spec.projections().getFirst().aggregation().isPresent();
  }

  private void update(String column, Object value) {
    service.updateRows(dataset,
        List.of(new DatasetRowUpdate(new DatasetRowKey(1L, Map.of()), Map.of(column, value))), false);
  }

  private List<DatasetRowUpdate> capturedUpserts() {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<DatasetRowUpdate>> rows = ArgumentCaptor.forClass(List.class);
    verify(editBackend).upsertRows(eq(dataset), rows.capture());
    return rows.getValue();
  }

  private void answerQueries(java.util.function.Function<QuerySpec, List<QueryBatch>> answer) {
    when(queryBackend.open(eq(dataset), any())).thenAnswer(invocation -> {
      QuerySpec spec = invocation.getArgument(1);
      queries.add(spec);
      return new Cursor(answer.apply(spec));
    });
  }

  private static DatasetMetadata dataset() {
    var dataset = new DatasetMetadata();
    dataset.setMeasureName("Machine data");
    dataset.setStorageName("machine");
    dataset.setTimestampField("s0::timestamp");
    List<EventProperty> properties = new ArrayList<>();
    properties.add(property("timestamp", XSD.LONG.toString(), false));
    properties.add(property("machine", XSD.STRING.toString(), true));
    properties.add(property("state", XSD.STRING.toString(), false));
    properties.add(property("temp", XSD.FLOAT.toString(), false));
    properties.add(property("count", XSD.INTEGER.toString(), false));
    var schema = new EventSchema();
    schema.setEventProperties(properties);
    dataset.setEventSchema(schema);
    return dataset;
  }

  private static EventPropertyPrimitive property(String name, String type, boolean dimension) {
    var property = new EventPropertyPrimitive();
    property.setRuntimeName(name);
    property.setRuntimeType(type);
    property.setPropertyScope(
        (dimension ? PropertyScope.DIMENSION_PROPERTY : PropertyScope.MEASUREMENT_PROPERTY).name());
    return property;
  }

  private static final class Cursor implements DatasetQueryCursor {
    private final Iterator<QueryBatch> batches;

    private Cursor(List<QueryBatch> batches) {
      this.batches = batches.iterator();
    }

    @Override
    public boolean hasNext() {
      return batches.hasNext();
    }

    @Override
    public QueryBatch next() {
      return batches.next();
    }

    @Override
    public void close() {
    }
  }
}
