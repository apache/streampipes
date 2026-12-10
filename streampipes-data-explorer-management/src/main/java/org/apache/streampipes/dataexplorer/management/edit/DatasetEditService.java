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
import org.apache.streampipes.dataexplorer.api.query.DatasetAdministrationBackend;
import org.apache.streampipes.dataexplorer.api.query.QueryBatch;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionOptions;
import org.apache.streampipes.dataexplorer.api.query.QuerySpec;
import org.apache.streampipes.dataexplorer.api.query.QuerySpecBuilder;
import org.apache.streampipes.dataexplorer.api.query.QueryTimestampFormat;
import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.model.dataset.AggregationFunction;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.vocabulary.SO;
import org.apache.streampipes.vocabulary.XSD;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

  public DatasetEditCapabilities capabilities() {
    return new DatasetEditCapabilities(backend.isPresent(), MAX_ROWS_PER_REQUEST);
  }

  /**
   * Overwrites measurement values of existing events. Timestamps and dimensions identify an event and cannot be
   * changed here.
   *
   * @return the number of changed events
   */
  public int updateRows(DatasetMetadata dataset, List<DatasetRowUpdate> updates) {
    var storage = requireBackend();
    requireRowCount(updates == null ? 0 : updates.size());
    var columns = new Columns(dataset);
    var normalized = new ArrayList<DatasetRowUpdate>(updates.size());
    for (var update : updates) {
      if (update == null || update.key() == null || update.values().isEmpty()) {
        throw new IllegalArgumentException("Every update needs a row key and at least one value");
      }
      Map<String, Object> values = new LinkedHashMap<>();
      update.values().forEach((name, value) -> values.put(name, columns.coerce(name, value)));
      normalized.add(new DatasetRowUpdate(columns.completeKey(update.key()), values));
    }
    storage.upsertRows(dataset, normalized);
    return normalized.size();
  }

  /**
   * Removes single events.
   *
   * @return the number of requested deletions; a key without a stored event is not an error
   */
  public int deleteRows(DatasetMetadata dataset, List<DatasetRowKey> keys) {
    var storage = requireBackend();
    requireRowCount(keys == null ? 0 : keys.size());
    var columns = new Columns(dataset);
    var normalized = keys.stream().map(columns::completeKey).toList();
    storage.deleteRows(dataset, normalized);
    return normalized.size();
  }

  public DatasetReplacePreview previewReplace(DatasetMetadata dataset, DatasetReplaceRequest request) {
    requireBackend();
    var columns = new Columns(dataset);
    var replacement = new Replacement(columns, request);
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

  public DatasetReplaceResult replace(DatasetMetadata dataset, DatasetReplaceRequest request) {
    var storage = requireBackend();
    var columns = new Columns(dataset);
    var replacement = new Replacement(columns, request);
    return new DatasetReplaceResult(columns.isDimension(request.column())
        ? replaceDimension(storage, dataset, columns, request, replacement)
        : replaceMeasurement(storage, dataset, columns, request, replacement));
  }

  /** Only the changed column is written back, so all other values of an event are untouched. */
  private long replaceMeasurement(DatasetEditBackend storage,
                                  DatasetMetadata dataset,
                                  Columns columns,
                                  DatasetReplaceRequest request,
                                  Replacement replacement) {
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
   * processed after their target, otherwise events would be moved twice.
   */
  private long replaceDimension(DatasetEditBackend storage,
                                DatasetMetadata dataset,
                                Columns columns,
                                DatasetReplaceRequest request,
                                Replacement replacement) {
    var moves = dimensionMoves(dataset, request, replacement);
    long changed = 0;
    for (var source : processingOrder(moves)) {
      changed += moveDimensionValue(storage, dataset, columns, request, source, moves.get(source));
    }
    return changed;
  }

  private long moveDimensionValue(DatasetEditBackend storage,
                                  DatasetMetadata dataset,
                                  Columns columns,
                                  DatasetReplaceRequest request,
                                  String source,
                                  String target) {
    var query = timeRange(QuerySpec.builder(), request)
        .where(new QuerySpec.Comparison(request.column(), QuerySpec.Operator.EQ, new QuerySpec.Literal(source)))
        .select(columns.measurements())
        .select(columns.dimensions())
        .build();
    var pending = new ArrayList<DatasetRowUpdate>();
    long[] state = {0, Long.MAX_VALUE, Long.MIN_VALUE};
    forEachRow(dataset, query, row -> {
      Map<String, Object> values = new LinkedHashMap<>();
      for (var name : columns.measurements()) {
        var value = row.value(name);
        if (value != null) {
          values.put(name, value);
        }
      }
      if (values.isEmpty()) {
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
      storage.deleteRange(dataset, Map.of(request.column(), source), state[1], state[2]);
    }
    return state[0];
  }

  /** Old value to new value, for every stored value of the dimension that the replacement changes. */
  private Map<String, String> dimensionMoves(DatasetMetadata dataset,
                                             DatasetReplaceRequest request,
                                             Replacement replacement) {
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

  private Map<String, Long> dimensionCounts(DatasetMetadata dataset, Columns columns, DatasetReplaceRequest request) {
    Map<String, Long> counts = new LinkedHashMap<>();
    var countable = columns.measurements().stream().findFirst();
    if (countable.isEmpty()) {
      return counts;
    }
    var query = timeRange(QuerySpec.builder(), request)
        .aggregate(countable.get(), AggregationFunction.COUNT)
        .groupBy(request.column())
        .build();
    try (var cursor = queries.open(dataset, query, QueryExecutionOptions.defaults())) {
      while (cursor.hasNext()) {
        var batch = cursor.next();
        var value = batch.tags().get(request.column());
        if (value != null) {
          counts.merge(value, countCell(batch), Long::sum);
        }
      }
    }
    return counts;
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

  private static QuerySpecBuilder timeRange(QuerySpecBuilder builder, DatasetReplaceRequest request) {
    if (request.startDate() != null) {
      builder.where(new QuerySpec.TimestampComparison(QuerySpec.Operator.GE, request.startDate()));
    }
    if (request.endDate() != null) {
      builder.where(new QuerySpec.TimestampComparison(QuerySpec.Operator.LE, request.endDate()));
    }
    return builder;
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

    DatasetRowKey key(Columns columns) {
      Map<String, String> dimensions = new LinkedHashMap<>();
      for (var dimension : columns.dimensions()) {
        var value = value(dimension);
        dimensions.put(dimension, value == null || value.toString().isEmpty() ? null : value.toString());
      }
      return new DatasetRowKey(timestamp(), dimensions);
    }
  }

  /** The text replacement of one request, as query predicate and as function on a single value. */
  private static final class Replacement {
    private final DatasetReplaceRequest request;
    private final UnaryOperator<String> function;

    Replacement(Columns columns, DatasetReplaceRequest request) {
      if (request == null || request.column() == null || request.search() == null || request.search().isEmpty()) {
        throw new IllegalArgumentException("A column and a search text are required");
      }
      if (request.search().contains("\n") || request.search().contains("\r")) {
        throw new IllegalArgumentException("The search text must not contain line breaks");
      }
      if (request.startDate() != null && request.endDate() != null && request.startDate() > request.endDate()) {
        throw new IllegalArgumentException("The start of the time range is after its end");
      }
      columns.requireText(request.column());
      this.request = request;
      var search = request.search();
      var replacement = request.replacement() == null ? "" : request.replacement();
      if (request.wholeValue()) {
        function = value -> (request.caseSensitive() ? value.equals(search) : value.equalsIgnoreCase(search))
            ? replacement : value;
      } else {
        var pattern = Pattern.compile(Pattern.quote(search),
            request.caseSensitive() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        var quoted = Matcher.quoteReplacement(replacement);
        function = value -> pattern.matcher(value).replaceAll(quoted);
      }
    }

    String apply(String value) {
      return function.apply(value);
    }

    /** Narrows the scan in the storage; {@link #apply(String)} stays authoritative for what changes. */
    List<QuerySpec.Predicate> predicates() {
      var builder = timeRange(QuerySpec.builder(), request).select(request.column());
      if (request.wholeValue() && request.caseSensitive()) {
        builder.where(new QuerySpec.Comparison(request.column(), QuerySpec.Operator.EQ,
            new QuerySpec.Literal(request.search())));
      } else {
        var expression = (request.caseSensitive() ? "" : "(?i)")
            + (request.wholeValue() ? "^" : "") + quote(request.search()) + (request.wholeValue() ? "$" : "");
        builder.where(new QuerySpec.Comparison(request.column(), QuerySpec.Operator.MATCH,
            new QuerySpec.Literal(expression)));
      }
      return builder.build().predicates();
    }

    QuerySpecBuilder matchingRows() {
      var builder = QuerySpec.builder();
      predicates().forEach(builder::where);
      return builder;
    }

    /** Escapes every character with a meaning in regular expressions, in a way all common dialects accept. */
    private static String quote(String text) {
      var quoted = new StringBuilder();
      for (char character : text.toCharArray()) {
        if ("\\.+*?()|[]{}^$".indexOf(character) >= 0) {
          quoted.append('\\');
        }
        quoted.append(character);
      }
      return quoted.toString();
    }
  }

  /** The columns of a dataset by their role for editing. */
  private static final class Columns {
    private final Map<String, EventProperty> measurements = new LinkedHashMap<>();
    private final List<String> dimensions = new ArrayList<>();
    private final String timestamp;

    Columns(DatasetMetadata dataset) {
      timestamp = dataset.getTimestampField();
      if (dataset.getEventSchema() == null || dataset.getEventSchema().getEventProperties() == null) {
        return;
      }
      for (var property : dataset.getEventSchema().getEventProperties()) {
        var name = property.getRuntimeName();
        if (name == null || timestamp != null && timestamp.endsWith(name)) {
          continue;
        }
        if (property instanceof EventPropertyPrimitive
            && PropertyScope.DIMENSION_PROPERTY.name().equals(property.getPropertyScope())) {
          dimensions.add(name);
        } else {
          measurements.put(name, property);
        }
      }
    }

    List<String> dimensions() {
      return dimensions;
    }

    List<String> measurements() {
      return List.copyOf(measurements.keySet());
    }

    boolean isDimension(String column) {
      return dimensions.contains(column);
    }

    void requireText(String column) {
      if (isDimension(column)) {
        return;
      }
      if (!(measurements.get(column) instanceof EventPropertyPrimitive primitive)
          || !XSD.STRING.toString().equals(primitive.getRuntimeType())) {
        throw new IllegalArgumentException("Column '%s' is not a text column of this dataset".formatted(column));
      }
    }

    DatasetRowKey completeKey(DatasetRowKey key) {
      if (key == null) {
        throw new IllegalArgumentException("A row key is required");
      }
      for (var name : key.dimensions().keySet()) {
        if (!dimensions.contains(name)) {
          throw new IllegalArgumentException("'%s' is not a dimension of this dataset".formatted(name));
        }
      }
      Map<String, String> complete = new LinkedHashMap<>();
      for (var dimension : dimensions) {
        var value = key.dimensions().get(dimension);
        complete.put(dimension, value == null || value.isEmpty() ? null : value);
      }
      return new DatasetRowKey(key.timestamp(), complete);
    }

    Object coerce(String column, Object value) {
      if (isDimension(column)) {
        throw new IllegalArgumentException(
            "Dimension '%s' identifies the row; change it with search and replace".formatted(column));
      }
      if (!(measurements.get(column) instanceof EventPropertyPrimitive primitive)) {
        throw new IllegalArgumentException("Column '%s' cannot be edited".formatted(column));
      }
      if (value == null || value instanceof String text && text.isEmpty() && !isText(primitive)) {
        throw new IllegalArgumentException("A value for column '%s' is required".formatted(column));
      }
      var type = primitive.getRuntimeType();
      try {
        if (XSD.INTEGER.toString().equals(type) || XSD.LONG.toString().equals(type)) {
          return integer(value);
        } else if (XSD.FLOAT.toString().equals(type) || XSD.DOUBLE.toString().equals(type)
            || SO.NUMBER.equals(type)) {
          double number = value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString().trim());
          if (!Double.isFinite(number)) {
            throw new NumberFormatException();
          }
          return number;
        } else if (XSD.BOOLEAN.toString().equals(type)) {
          return bool(value);
        }
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("'%s' is not a valid value for column '%s'".formatted(value, column));
      }
      if (!(value instanceof String)) {
        throw new IllegalArgumentException("Column '%s' requires a text value".formatted(column));
      }
      return value;
    }

    private boolean isText(EventPropertyPrimitive primitive) {
      return XSD.STRING.toString().equals(primitive.getRuntimeType());
    }

    private Object integer(Object value) {
      if (value instanceof Number number) {
        double asDouble = number.doubleValue();
        if (asDouble != Math.rint(asDouble) || Double.isInfinite(asDouble)) {
          throw new NumberFormatException();
        }
        return number.longValue();
      }
      return Long.parseLong(value.toString().trim());
    }

    private Object bool(Object value) {
      if (value instanceof Boolean) {
        return value;
      }
      var text = value.toString().trim();
      if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
        return Boolean.parseBoolean(text);
      }
      throw new NumberFormatException();
    }
  }
}
