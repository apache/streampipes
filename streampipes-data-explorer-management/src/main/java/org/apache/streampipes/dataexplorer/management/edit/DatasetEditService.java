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

import org.apache.streampipes.dataexplorer.api.edit.DatasetEditBackend;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowKey;
import org.apache.streampipes.dataexplorer.api.edit.DatasetRowUpdate;
import org.apache.streampipes.dataexplorer.api.edit.ExactIntegers;
import org.apache.streampipes.dataexplorer.api.query.DatasetAdministrationBackend;
import org.apache.streampipes.dataexplorer.api.query.QueryBatch;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionOptions;
import org.apache.streampipes.dataexplorer.api.query.QuerySpec;
import org.apache.streampipes.dataexplorer.api.query.QuerySpecBuilder;
import org.apache.streampipes.dataexplorer.api.query.QueryTimestampFormat;
import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.model.dataset.AggregationFunction;
import org.apache.streampipes.model.dataset.DatasetMetadata;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Changes individual stored events of a dataset: single values, whole rows, and text within one column.
 *
 * <p>The service only relies on the typed query model and on {@link DatasetEditBackend}, so it works for every
 * storage that provides that backend. No operation is transactional. A sequence that moves events always writes
 * the new events before it removes the old ones, so an interruption leaves duplicates, never a gap.</p>
 */
public final class DatasetEditService {

  public static final int MAX_ROWS_PER_REQUEST = 1000;
  static final int WRITE_CHUNK_SIZE = 5000;
  static final int SAMPLE_SIZE = 20;
  private static final String TIME = "time";
  private static final String ALL_COLUMNS = "*";

  private final DatasetQueryService queries;
  private final DatasetAdministrationBackend administration;
  private final Optional<DatasetEditBackend> backend;

  public DatasetEditService(DatasetQueryService queries,
                            DatasetAdministrationBackend administration,
                            Optional<DatasetEditBackend> backend) {
    this.queries = queries;
    this.administration = administration;
    this.backend = backend;
  }

  public DatasetEditCapabilities capabilities(DatasetMetadata dataset) {
    var mismatches = backend
        .map(storage -> storage.identityConflicts(dataset, new DatasetEditColumns(dataset).dimensions()))
        .orElse(List.of());
    return new DatasetEditCapabilities(backend.isPresent(), MAX_ROWS_PER_REQUEST, mismatches);
  }

  /**
   * Overwrites measurement values of existing events. Timestamps and dimensions identify an event and cannot be
   * changed here. Nothing is written when one of the events does not exist any more, because the storage would
   * create an event that only holds the changed values.
   *
   * @param ignoreStorageMismatch make the change although the stored events do not match the schema
   */
  public DatasetChangedRows updateRows(DatasetMetadata dataset,
                                       List<DatasetRowUpdate> updates,
                                       boolean ignoreStorageMismatch) {
    var storage = requireBackend();
    requireRowCount(updates == null ? 0 : updates.size());
    var columns = new DatasetEditColumns(dataset);
    var normalized = new ArrayList<DatasetRowUpdate>(updates.size());
    for (var update : updates) {
      if (update == null || update.key() == null || update.values().isEmpty()) {
        throw new IllegalArgumentException("Every update needs a row key and at least one value");
      }
      Map<String, Object> values = new LinkedHashMap<>();
      update.values().forEach((name, value) -> values.put(name, columns.coerce(name, value)));
      normalized.add(new DatasetRowUpdate(columns.completeKey(update.key()), values));
    }
    boolean mismatch = hasIgnoredStorageMismatch(storage, dataset, columns, ignoreStorageMismatch);
    var keys = normalized.stream().map(DatasetRowUpdate::key).toList();
    var existing = storage.existingRows(dataset, keys);
    long missing = keys.stream().filter(key -> !existing.contains(key)).count();
    if (missing > 0) {
      throw new IllegalArgumentException(
          "%d of the changed events do not exist any more. Reload the data and try again.".formatted(missing));
    }
    storage.upsertRows(dataset, normalized);
    return new DatasetChangedRows(normalized.size(), mismatch);
  }

  /**
   * Removes single events.
   *
   * @param ignoreStorageMismatch delete although the stored events do not match the schema
   * @return the number of requested deletions; a key without a stored event is not an error
   */
  public DatasetChangedRows deleteRows(DatasetMetadata dataset,
                                       List<DatasetRowKey> keys,
                                       boolean ignoreStorageMismatch) {
    var storage = requireBackend();
    requireRowCount(keys == null ? 0 : keys.size());
    var columns = new DatasetEditColumns(dataset);
    var normalized = keys.stream().map(columns::completeKey).toList();
    boolean mismatch = hasIgnoredStorageMismatch(storage, dataset, columns, ignoreStorageMismatch);
    storage.deleteRows(dataset, normalized);
    return new DatasetChangedRows(normalized.size(), mismatch);
  }

  public DatasetReplacePreview previewReplace(DatasetMetadata dataset, DatasetReplaceRequest request) {
    requireBackend();
    var columns = new DatasetEditColumns(dataset);
    var replacement = new DatasetTextReplacement(columns, request);
    if (columns.isDimension(request.column())) {
      var moves = dimensionMoves(dataset, request, replacement);
      var counts = dimensionCounts(dataset, columns, request);
      var existing = dimensionValues(dataset, request.column());
      var targets = new HashSet<String>();
      boolean merges = false;
      long matches = 0;
      var samples = new ArrayList<DatasetReplaceSample>();
      for (var move : moves.entrySet()) {
        long count = counts.getOrDefault(move.getKey(), 0L);
        if (count == 0) {
          continue;
        }
        matches += count;
        merges |= existing.contains(move.getValue()) || !targets.add(move.getValue());
        if (samples.size() < SAMPLE_SIZE) {
          samples.add(new DatasetReplaceSample(null, move.getKey(), move.getValue(), count));
        }
      }
      return new DatasetReplacePreview(matches, true, merges, samples);
    }
    long matches = count(dataset, request.column(), replacement.predicates());
    var samples = new ArrayList<DatasetReplaceSample>();
    var sampleQuery = replacement.matchingRows().select(request.column()).limit(SAMPLE_SIZE).build();
    forEachRow(dataset, sampleQuery, (row) -> {
      var before = row.text(request.column());
      if (before != null && samples.size() < SAMPLE_SIZE) {
        samples.add(new DatasetReplaceSample(row.timestamp(), before, replacement.apply(before), null));
      }
    });
    return new DatasetReplacePreview(matches, false, false, samples);
  }

  /**
   * @param ignoreStorageMismatch replace although the stored events do not match the schema
   */
  public DatasetChangedRows replace(DatasetMetadata dataset,
                                    DatasetReplaceRequest request,
                                    boolean ignoreStorageMismatch) {
    var storage = requireBackend();
    var columns = new DatasetEditColumns(dataset);
    var replacement = new DatasetTextReplacement(columns, request);
    boolean mismatch = hasIgnoredStorageMismatch(storage, dataset, columns, ignoreStorageMismatch);
    long changed = columns.isDimension(request.column())
        ? replaceDimension(storage, dataset, columns, request, replacement)
        : replaceMeasurement(storage, dataset, columns, request, replacement);
    return new DatasetChangedRows(changed, mismatch);
  }

  /**
   * An event is addressed by its timestamp and the dimensions of the schema. If the storage identifies events by
   * other properties, a change reaches further than the events it names: several events are deleted or merged,
   * or a new, incomplete event is written. Such a change is only made on explicit request.
   *
   * @return true if there is a mismatch that the caller chose to ignore
   */
  private boolean hasIgnoredStorageMismatch(DatasetEditBackend storage,
                                            DatasetMetadata dataset,
                                            DatasetEditColumns columns,
                                            boolean ignoreStorageMismatch) {
    var conflicts = storage.identityConflicts(dataset, columns.dimensions());
    if (conflicts.isEmpty()) {
      return false;
    }
    if (!ignoreStorageMismatch) {
      throw new IllegalArgumentException(("The stored events of this dataset do not match its schema (%s), so a "
          + "change can affect events other than the selected ones. Set ignoreStorageMismatch=true to change the "
          + "data anyway.").formatted(String.join(", ", conflicts)));
    }
    return true;
  }

  /** Only the changed column is written back, so all other values of an event are untouched. */
  private long replaceMeasurement(DatasetEditBackend storage,
                                  DatasetMetadata dataset,
                                  DatasetEditColumns columns,
                                  DatasetReplaceRequest request,
                                  DatasetTextReplacement replacement) {
    var query = replacement.matchingRows().select(request.column()).select(columns.dimensions()).build();
    var pending = new ArrayList<DatasetRowUpdate>();
    long[] changed = {0};
    forEachRow(dataset, query, row -> {
      var before = row.text(request.column());
      if (before == null) {
        return;
      }
      var after = replacement.apply(before);
      if (after.equals(before)) {
        return;
      }
      pending.add(new DatasetRowUpdate(row.key(columns), Map.of(request.column(), after)));
      changed[0]++;
      if (pending.size() >= WRITE_CHUNK_SIZE) {
        storage.upsertRows(dataset, List.copyOf(pending));
        pending.clear();
      }
    });
    if (!pending.isEmpty()) {
      storage.upsertRows(dataset, pending);
    }
    return changed[0];
  }

  /**
   * A dimension value is part of the identity of an event, so the events are written again with the new value
   * and the old ones are removed afterwards. Values whose replacement is itself about to be replaced are
   * processed after their target, otherwise events would be moved twice. Nothing is changed when one of the
   * events cannot be written again without losing precision.
   */
  private long replaceDimension(DatasetEditBackend storage,
                                DatasetMetadata dataset,
                                DatasetEditColumns columns,
                                DatasetReplaceRequest request,
                                DatasetTextReplacement replacement) {
    var moves = dimensionMoves(dataset, request, replacement);
    var order = processingOrder(moves);
    order.forEach(source -> requireExactIntegers(dataset, columns, request, source));
    long changed = 0;
    for (var source : order) {
      changed += moveDimensionValue(storage, dataset, columns, request, source, moves.get(source));
    }
    return changed;
  }

  /**
   * Every stored property of an event is carried over, also one that the schema of the dataset does not list,
   * because the old events are removed as a whole. An event without any value to carry over cannot be written
   * again; it stays as it is, and so does every event of the old value that shares its timestamp.
   */
  private long moveDimensionValue(DatasetEditBackend storage,
                                  DatasetMetadata dataset,
                                  DatasetEditColumns columns,
                                  DatasetReplaceRequest request,
                                  String source,
                                  String target) {
    var query = eventsOf(request, source).select(ALL_COLUMNS).build();
    var pending = new ArrayList<DatasetRowUpdate>();
    long[] state = {0, Long.MAX_VALUE, Long.MIN_VALUE};
    var kept = new TreeSet<Long>();
    forEachRow(dataset, query, row -> {
      Map<String, Object> values = new LinkedHashMap<>();
      for (var name : row.columns()) {
        var value = row.value(name);
        if (value != null && !TIME.equals(name) && !columns.isDimension(name)) {
          values.put(name, value);
        }
      }
      if (values.isEmpty()) {
        kept.add(row.timestamp());
        return;
      }
      var key = row.key(columns);
      Map<String, String> dimensions = new LinkedHashMap<>(key.dimensions());
      dimensions.put(request.column(), target.isEmpty() ? null : target);
      pending.add(new DatasetRowUpdate(new DatasetRowKey(key.timestamp(), dimensions), values));
      state[0]++;
      state[1] = Math.min(state[1], key.timestamp());
      state[2] = Math.max(state[2], key.timestamp());
      if (pending.size() >= WRITE_CHUNK_SIZE) {
        storage.upsertRows(dataset, List.copyOf(pending));
        pending.clear();
      }
    });
    if (!pending.isEmpty()) {
      storage.upsertRows(dataset, pending);
    }
    if (state[0] > 0) {
      var old = Map.of(request.column(), source);
      long start = state[1];
      for (long timestamp : kept.subSet(state[1], true, state[2], true)) {
        if (timestamp > start) {
          storage.deleteByDimensions(dataset, old, start, timestamp - 1);
        }
        start = timestamp + 1;
      }
      if (start <= state[2]) {
        storage.deleteByDimensions(dataset, old, start, state[2]);
      }
    }
    return state[0];
  }

  /**
   * Queries return numbers as floating point values, which cannot hold every large integer. Moving such an
   * event would silently round it, so the replacement is refused before anything is written.
   */
  private void requireExactIntegers(DatasetMetadata dataset,
                                    DatasetEditColumns columns,
                                    DatasetReplaceRequest request,
                                    String source) {
    var integers = columns.integers();
    if (integers.isEmpty()) {
      return;
    }
    var builder = eventsOf(request, source);
    for (var column : integers) {
      builder.aggregate(column, AggregationFunction.MAX).aggregate(column, AggregationFunction.MIN);
    }
    try (var cursor = queries.open(dataset, builder.build(), QueryExecutionOptions.defaults())) {
      while (cursor.hasNext()) {
        var batch = cursor.next();
        int time = batch.columns().indexOf(TIME);
        for (var row : batch.rows()) {
          for (int i = 0; i < row.size(); i++) {
            if (i != time && row.get(i) instanceof Number number
                && ExactIntegers.exceedsDoublePrecision(number)) {
              throw new IllegalArgumentException(("Events with the value '%s' hold integers that are too large "
                  + "to be written again without rounding, so '%s' cannot be replaced for them")
                  .formatted(source, request.column()));
            }
          }
        }
      }
    }
  }

  private static QuerySpecBuilder eventsOf(DatasetReplaceRequest request, String dimensionValue) {
    return DatasetTextReplacement.timeRange(QuerySpec.builder(), request).where(new QuerySpec.Comparison(request.column(),
        QuerySpec.Operator.EQ, new QuerySpec.Literal(dimensionValue)));
  }

  /** Old value to new value, for every stored value of the dimension that the replacement changes. */
  private Map<String, String> dimensionMoves(DatasetMetadata dataset,
                                             DatasetReplaceRequest request,
                                             DatasetTextReplacement replacement) {
    Map<String, String> moves = new LinkedHashMap<>();
    for (var value : dimensionValues(dataset, request.column())) {
      var replaced = replacement.apply(value);
      if (!replaced.equals(value)) {
        moves.put(value, replaced);
      }
    }
    return moves;
  }

  private Set<String> dimensionValues(DatasetMetadata dataset, String column) {
    var values = new LinkedHashSet<String>();
    var stored = administration.dimensionValues(dataset, List.of(column)).get(column);
    if (stored instanceof Iterable<?> iterable) {
      iterable.forEach(value -> values.add(String.valueOf(value)));
    }
    return values;
  }

  /**
   * Events per value of the dimension. An event does not need a value in every column, so every measurement
   * column is counted and the best filled one tells the number of events.
   */
  private Map<String, Long> dimensionCounts(DatasetMetadata dataset, DatasetEditColumns columns, DatasetReplaceRequest request) {
    Map<String, Long> counts = new LinkedHashMap<>();
    if (columns.measurements().isEmpty()) {
      return counts;
    }
    var builder = DatasetTextReplacement.timeRange(QuerySpec.builder(), request).groupBy(request.column());
    columns.measurements().forEach(column -> builder.aggregate(column, AggregationFunction.COUNT));
    try (var cursor = queries.open(dataset, builder.build(), QueryExecutionOptions.defaults())) {
      while (cursor.hasNext()) {
        var batch = cursor.next();
        var value = batch.tags().get(request.column());
        if (value != null) {
          counts.merge(value, highestCount(batch), Long::sum);
        }
      }
    }
    return counts;
  }

  private long highestCount(QueryBatch batch) {
    int time = batch.columns().indexOf(TIME);
    long total = 0;
    for (var row : batch.rows()) {
      long highest = 0;
      for (int i = 0; i < row.size(); i++) {
        if (i != time && row.get(i) instanceof Number number) {
          highest = Math.max(highest, number.longValue());
        }
      }
      total += highest;
    }
    return total;
  }

  private long count(DatasetMetadata dataset, String column, List<QuerySpec.Predicate> predicates) {
    var builder = QuerySpec.builder().aggregate(column, AggregationFunction.COUNT);
    predicates.forEach(builder::where);
    long total = 0;
    try (var cursor = queries.open(dataset, builder.build(), QueryExecutionOptions.defaults())) {
      while (cursor.hasNext()) {
        total += countCell(cursor.next());
      }
    }
    return total;
  }

  private long countCell(QueryBatch batch) {
    int time = batch.columns().indexOf(TIME);
    long total = 0;
    for (var row : batch.rows()) {
      for (int i = 0; i < row.size(); i++) {
        if (i != time && row.get(i) instanceof Number number) {
          total += number.longValue();
        }
      }
    }
    return total;
  }

  /**
   * Orders the values so that a value is handled before every value that is replaced by it.
   */
  static List<String> processingOrder(Map<String, String> moves) {
    var ordered = new ArrayList<String>();
    var done = new HashSet<String>();
    for (var start : moves.keySet()) {
      var chain = new ArrayList<String>();
      var current = start;
      while (current != null && moves.containsKey(current) && !done.contains(current)) {
        if (chain.contains(current)) {
          throw new IllegalArgumentException(
              "The replacement would swap existing values with each other, which is not supported");
        }
        chain.add(current);
        current = moves.get(current);
      }
      for (int i = chain.size() - 1; i >= 0; i--) {
        ordered.add(chain.get(i));
        done.add(chain.get(i));
      }
    }
    return ordered;
  }

  private void forEachRow(DatasetMetadata dataset, QuerySpec query, RowConsumer consumer) {
    try (var cursor = queries.open(dataset, query, QueryExecutionOptions.defaults())) {
      var format = cursor.timestampFormat();
      while (cursor.hasNext()) {
        var batch = cursor.next();
        for (var cells : batch.rows()) {
          consumer.accept(new Row(batch, cells, format));
        }
      }
    }
  }

  private DatasetEditBackend requireBackend() {
    return backend.orElseThrow(
        () -> new UnsupportedOperationException("The configured storage does not support editing stored events"));
  }

  private void requireRowCount(int count) {
    if (count == 0) {
      throw new IllegalArgumentException("No rows provided");
    }
    if (count > MAX_ROWS_PER_REQUEST) {
      throw new IllegalArgumentException("At most %d rows can be changed per request".formatted(MAX_ROWS_PER_REQUEST));
    }
  }

  @FunctionalInterface
  private interface RowConsumer {
    void accept(Row row);
  }

  /** One result row with access by column name; dimensions may arrive as columns or as series tags. */
  private record Row(QueryBatch batch, List<Object> cells, QueryTimestampFormat format) {

    List<String> columns() {
      return batch.columns();
    }

    Object value(String column) {
      int index = batch.columns().indexOf(column);
      return index >= 0 ? cells.get(index) : batch.tags().get(column);
    }

    String text(String column) {
      return value(column) instanceof String text ? text : null;
    }

    long timestamp() {
      return format.toEpochMillis(value(TIME));
    }

    DatasetRowKey key(DatasetEditColumns columns) {
      Map<String, String> dimensions = new LinkedHashMap<>();
      for (var dimension : columns.dimensions()) {
        var value = value(dimension);
        dimensions.put(dimension, value == null || value.toString().isEmpty() ? null : value.toString());
      }
      return new DatasetRowKey(timestamp(), dimensions);
    }
  }
}
