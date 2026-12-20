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

package org.apache.streampipes.dataexplorer.management;

import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.api.query.DatasetQuery;
import org.apache.streampipes.dataexplorer.api.query.DatasetQueryBackend;
import org.apache.streampipes.dataexplorer.api.query.DatasetQueryCursor;
import org.apache.streampipes.dataexplorer.api.query.QueryExecutionOptions;
import org.apache.streampipes.dataexplorer.api.query.QuerySpec;
import org.apache.streampipes.dataexplorer.query.DatasetQueryFields;
import org.apache.streampipes.dataexplorer.query.QueryResultCollector;
import org.apache.streampipes.model.dataset.DataLakeQueryOrdering;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.SpQueryResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Stateless application entry point for REST and internal typed-query callers. */
public final class DatasetQueryService implements AutoCloseable {
  private final IDatasetMetadataManagement catalog;
  private final DatasetQueryBackend backend;
  private final QueryPlanner planner;

  public DatasetQueryService(IDatasetMetadataManagement catalog, DatasetQueryBackend backend) {
    this.catalog = catalog;
    this.backend = backend;
    this.planner = new QueryPlanner(backend);
  }

  @Override
  public void close() {
    backend.close();
  }

  public SpQueryResult query(DatasetQuery query, QueryExecutionOptions options) {
    var dataset = catalog.getById(query.datasetId().value());
    if (dataset == null) {
      throw new IllegalArgumentException("Unknown dataset: " + query.datasetId().value());
    }
    return query(dataset, query.specification(), options);
  }

  public DatasetQueryCursor open(DatasetMetadata dataset, QuerySpec query, QueryExecutionOptions options) {
    backend.capabilities().validate(query);
    var planned = planner.plan(dataset, query, options);
    backend.capabilities().validate(planned);
    return backend.open(dataset, planned, options);
  }

  public SpQueryResult query(DatasetMetadata dataset, QuerySpec query, QueryExecutionOptions options) {
    try (var cursor = open(dataset, query, options)) {
      return QueryResultCollector.collect(cursor, options);
    }
  }

  /**
   * Returns the timestamp of the latest event of each dataset, keyed by the element ID of the dataset.
   */
  public Map<String, Long> getLatestTimestamps(List<DatasetMetadata> datasets) {
    Map<String, Long> timestamps = new LinkedHashMap<>();
    long now = System.currentTimeMillis();
    var optimized = backend.latestTimestamps(datasets);
    for (var dataset : datasets) {
      var datasetId = dataset.getElementId();
      if (optimized.containsKey(datasetId)) {
        timestamps.put(datasetId, optimized.get(datasetId));
      } else {
        var field = DatasetQueryFields.firstCountableProperty(dataset);
        if (field.isEmpty()) {
          timestamps.put(datasetId, 0L);
          continue;
        }
        // A representative field is intentionally approximate when events omit that field.
        var query = QuerySpec.builder().select(field.get())
            .where(new QuerySpec.TimestampComparison(QuerySpec.Operator.GT, 0L))
            .where(new QuerySpec.TimestampComparison(QuerySpec.Operator.LT, now))
            .orderBy(DataLakeQueryOrdering.DESC).limit(1).build();
        var result = query(dataset, query, QueryExecutionOptions.defaults());
        long latest = result.getAllDataSeries().stream().flatMap(series -> series.getRows().stream()
            .map(row -> ((Number) row.get(series.getHeaders().indexOf("time"))).longValue()))
            .max(Long::compare).orElse(0L);
        timestamps.put(datasetId, latest);
      }
    }
    return timestamps;
  }
}
