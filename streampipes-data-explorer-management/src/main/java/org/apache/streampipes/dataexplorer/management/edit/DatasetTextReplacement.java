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

import org.apache.streampipes.dataexplorer.api.query.QuerySpec;
import org.apache.streampipes.dataexplorer.api.query.QuerySpecBuilder;

import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The text replacement of one request, as query predicate and as function on a single value. */
final class DatasetTextReplacement {
  private final DatasetReplaceRequest request;
  private final UnaryOperator<String> function;

  DatasetTextReplacement(DatasetEditColumns columns, DatasetReplaceRequest request) {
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

  /** Restricts a query to the time range of the request. */
  static QuerySpecBuilder timeRange(QuerySpecBuilder builder, DatasetReplaceRequest request) {
    if (request.startDate() != null) {
      builder.where(new QuerySpec.TimestampComparison(QuerySpec.Operator.GE, request.startDate()));
    }
    if (request.endDate() != null) {
      builder.where(new QuerySpec.TimestampComparison(QuerySpec.Operator.LE, request.endDate()));
    }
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
