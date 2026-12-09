<!--
Licensed to the Apache Software Foundation (ASF) under one or more
contributor license agreements.  See the NOTICE file distributed with
this work for additional information regarding copyright ownership.
The ASF licenses this file to You under the Apache License, Version 2.0
(the "License"); you may not use this file except in compliance with
the License.  You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->

# Dataset query SPI

The query layer replaces provider-facing imperative query construction with an immutable
`QuerySpec`. Existing REST endpoints, result DTOs, exports, and ingestion contracts remain compatible.

## Execution path

1. REST resources authorize the existing measurement-name routes and map transport syntax with
   `RestQuerySpecMapper` to `QuerySpec` and `QueryExecutionOptions`. Widget `forId` remains in REST.
2. The constructor-injected `DatasetQueryService` resolves catalog metadata once. Internal callers
   can use `DatasetQuery(DatasetId, QuerySpec)` directly; `DatasetId` is metadata `elementId`.
3. `QueryPlanner` performs optional auto-aggregation using typed helper queries against the resolved
   backend. It never reconstructs REST strings or calls back into the application service.
4. `DatasetQueryBackend` compiles and opens a closeable cursor. Native statements and database
   clients stay inside the provider implementation. Compilers perform no network I/O.
5. The application either collects bounded results into the existing `SpQueryResult`, or
   `DatasetExportService` writes every cursor batch to a configured export writer.

`DatasetAdministrationService` and `DatasetAdministrationBackend` own deletion and dimension discovery.
The optional backend latest-timestamp operation preserves Influx batching; missing entries fall back
  to typed queries. Storage failures propagate rather than being indistinguishable from empty datasets.

`DatasetQueryConfiguration` assembles the services at startup and injects them into REST and retention
scheduling. The dispatcher accepts an explicit provider registry and rejects unknown storage IDs.
Catalog/chart/permission wiring is shared in management, not repeated inside database providers.
There is currently one configured backend per deployment; this does not introduce per-dataset routing.

The former `IDataExplorerQueryManagement`, database-specific query management classes,
`QueryResultProvider`, `StreamedQueryResultProvider`, and `AutoAggregationHandler` are retired.
The native executor adapter remains for existing internal native-query consumers; application query
planning, metadata resolution and result-size policy no longer live in that adapter.

## Cursor and result contract

- A cursor represents one database query, including all series in backend order. Consumers use
  try-with-resources, also when stopping early or writing to a disconnected HTTP client.
- Influx uses native chunked results and a bounded handoff queue. IoTDB consumes its pooled native
  cursor in bounded batches. Neither provider advances a timestamp to derive the next page.
- A `QueryBatch` contains its own columns, group tags, and rows. Timestamp cells named `time` use
  the cursor's declared `timestampFormat()` (milliseconds by default). Null cells are retained at the SPI boundary; missing-row policy is applied by
  the application. Batches with the same columns and tags belong to the same result series.
- The chart-facing `DataSeries.tags` is `null` for ungrouped results and a nonempty map for
  grouped results. Empty maps used internally by `QueryBatch` must not leak into this response.
- `SpQueryResult.total` counts returned rows across all series. Its `lastTimestamp` is informational,
  never a continuation token. The existing serialized response model remains unchanged.
- The native query limit retains per-series semantics. `QueryExecutionOptions.maximumRows` is a
  separate global application budget, enforced while consuming results. An exceeded budget returns
  `TOO_MUCH_DATA` and a lower-bound count (maximum + 1), closes the cursor and discards collected rows.
- Export executes the requested query once, respects its limit/offset/order and writes every series.
  There is no timestamp increment, so duplicate timestamps and descending order are retained.
  Concurrent writes still follow the database's own isolation guarantees; the SPI promises no extra
  snapshot isolation. An export budget failure can occur after response bytes have been written.

## Semantics and compatibility

- Explicit timestamp comparisons use epoch milliseconds. Influx converts these to nanoseconds;
  the IoTDB implementation requires a server configured with millisecond timestamp precision.
- Legacy REST bounds remain exclusive (`time > start`, `time < end`). They are not silently changed
  to a half-open interval during this refactor.
- Predicate order and explicit AND/OR groups are preserved. Scalars retain their numeric type so
  that the InfluxQL renderer preserves integer versus decimal spellings.
- Time intervals describe fixed durations; their validated original spelling is retained for
  byte-for-byte legacy InfluxQL compatibility. A `TimeBucket` optionally carries a millisecond-precision
  `Duration` offset relative to the Unix epoch. Calendar buckets are not part of this version.
- `QuerySpecBuilder` is an optional construction helper that produces independent immutable
  specifications. It carries no database name, native statement, or provider behavior.
- Explicit `orderFields` allow providers such as Flux and PostgreSQL to sort by fields.
  Providers advertise field-ordering and bucket-offset support independently.
- Limits retain existing provider semantics (in particular Influx limits per series). This SPI
  uses a separate global execution budget and does not promise cross-provider snapshot isolation.
- The old builder interfaces, Influx builder, and clause parameter classes are retired.
  Influx regression tests use 64 frozen REST-input/output fixtures captured from the old builder,
  plus the existing explicit expected query strings. A null fixture command records a request
  rejected by the old builder. Tests never regenerate expectations from the new implementation.
- REST pagination arithmetic now rejects integer overflow rather than wrapping the offset.
  Missing count-query columns and malformed filter tuples produce argument validation errors.
- Historical REST grouping-identifier restrictions stay at the transport boundary. Typed SPI
  callers are not subject to those Influx-specific REST restrictions.

## Provider support

Influx supports the existing REST query feature set. Its compiler receives the database explicitly
rather than reading process environment variables itself.

IoTDB uses its recommended pooled native tree API, retaining `root.streampipes.<measurement>` so that
existing datasets are not redirected to empty table-model storage. It supports raw selection,
scalar and nested boolean filters, millisecond time bounds, ordering, positive limits, offsets,
and COUNT/SUM/MEAN/MIN/MAX/FIRST/LAST aggregates. Results are consumed before the native cursor is
closed, including on failure. Query pools are reused for the process lifetime; injected pools
remain caller-owned. Dimension grouping, time buckets, gap filling, regex predicates, and other
aggregates fail explicitly rather than returning null or silently ignoring clauses.

IoTDB table mode is a separate future provider/layout migration, not a client-library upgrade.

## IoTDB upgrade

The client and installer image target IoTDB **2.0.11** and the managed TsFile dependency is **2.4.0**,
matching that client's dependency. Run the matching server version: the upstream native-client
instructions discourage using a newer client with an older server.

The previous installer selected 1.3.0. Existing deployments must follow Apache IoTDB's supported
backup/export and upgrade procedure before adopting the new image. This code change does not
migrate existing volumes, switch storage models, or upgrade a running server.

Sources:
- https://iotdb.apache.org/UserGuide/latest/IoTDB-Introduction/Release-history_apache.html
- https://iotdb.apache.org/UserGuide/latest/API/Programming-Java-Native-API_apache.html
- https://iotdb.apache.org/UserGuide/latest/Deployment-and-Maintenance/Docker-Deployment_apache.html

## Validation

Run module tests and upstream dependencies:

```sh
mvn -pl streampipes-data-explorer-management -am test
```

An opt-in integration suite creates and removes uniquely named test datasets on an isolated server:

```sh
docker run --rm --name streampipes-query-test -p 127.0.0.1:16667:6667 \
  -e dn_rpc_address=0.0.0.0 apache/iotdb:2.0.11-standalone
mvn -pl streampipes-data-explorer-iotdb -am test -Diotdb.integration=true \
  -Dtest=IotDbQueryIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false
```

The host and port can be overridden with `iotdb.host` and `iotdb.port`. Integration tests are skipped
unless explicitly enabled. Tests assume the isolated server's default root credentials.

Schema-aware field/type validation and per-dataset physical bindings remain possible extensions.
The registry currently supports deployment-time selection of one provider.


## Bytefabrik consumer

The sibling `bytefabrik-platform` checkout is migrated to this SPI. Domain query factories return
`QuerySpec`; execution environments compile it internally. Their public execution contract
does not expose native query types. The Bytefabrik commons guide
(`bytefabrik-data-explorer-commons/QUERY_SPI.md` in that repository) describes the provider
capabilities, corrected Flux/PostgreSQL semantics, and validation commands.

The previous KPI bucket-alignment gap is resolved by `TimeBucket(interval, Optional<Duration>)`.
Bytefabrik `MultiKpiQuery` and `HourlyKpiQuery` preserve their start-time offset through that field.
The Influx compiler renders it as `time(interval,offsetMillisms)`.

Programmatic Bytefabrik queries retain inclusive bounds (`GE`/`LE`), while REST bounds remain
exclusive (`GT`/`LT`). Query construction helpers never multiply timestamp values to nanoseconds;
that conversion remains inside the Influx compiler.

### Query resource lifetime

`DatasetQueryBackend` is application-owned and closeable. Reuse it across requests and close it
at application shutdown. `DatasetServices.close()` forwards shutdown to its query backend;
the service-core Spring configuration registers this destruction callback explicitly.
Closing an individual cursor cancels only that query and releases its response resources.

The managed InfluxQL backend owns a dedicated HTTP connection pool, separate from legacy
writer and administration clients. It requests the selected timestamp encoding directly, decodes each
chunk into fresh rows, and transfers those rows to read-only batches without an intermediate
row copy. The result collector still copies rows into independent, mutable response rows
and converts timestamps only when the requested and actual formats differ. Borrowed native InfluxDB clients retain the
copying path because their callback row ownership is not controlled by the transport.

External applications can construct `InfluxQueryBackend(InfluxConnectionSettings)` once
per configured storage and close it at shutdown. Native-query callers can own an
`InfluxQueryTransport` with the same lifetime and use `open(Query)` with try-with-resources.
The existing supplier constructor remains available for callers that manage native clients;
it does not automatically enable managed connection reuse.

### Timestamp execution options

`QueryExecutionOptions.timestampFormat()` selects `QueryTimestampFormat.RFC3339` or an epoch
unit (nanoseconds through days). It is an execution preference, not part of `QuerySpec`;
time predicates always remain epoch milliseconds. Bytefabrik uses the same options type directly. `DataLakeQueryDefaults.options()` preserves
its RFC3339 default; StreamPipes defaults remain epoch milliseconds.

Backends receive options in `open(dataset, spec, options)` and declare the actual encoding on
the returned cursor. The default overload retains the millisecond cursor contract for IoTDB,
Flux and PostgreSQL. The collector and export service convert only when the actual format
and requested output differ.

Managed Influx queries omit `epoch` for RFC3339 or send the requested numeric unit. Fine-precision
numeric decoding preserves timestamp integer bits, including nanoseconds beyond double's exact
integer range, while other numeric fields retain their existing double representation.
Influx has no epoch-days encoding: it returns hours and the collector converts those to days.
The native-client compatibility path requests RFC3339 for microseconds/nanoseconds to avoid
influxdb-java's double decoding, then converts those strings to the requested numeric output.

`SpQueryResult.lastTimestamp` is converted to milliseconds from the output representation.
Seconds, minutes, hours and days therefore lose finer precision in this metadata too.
Selection semantics remain the last non-null timestamp seen per series (including filtered
rows), then the maximum across those series. Only these final values are converted for metadata.
Null tags, row order, row limits and independent mutable response rows remain unchanged.

Native RFC3339 strings pass through, including fractional spelling and precision: `.1Z` may
replace `.100Z`, and stored nanoseconds are no longer silently reduced to milliseconds.
Standard timestamp mapping functions have been retired; callers request a typed format instead.

### Query and administration ownership

The legacy `DataExplorerQueryExecutor` hierarchy and `DeleteQueryParams` are retired.
Reads and metadata counts compile `QuerySpec` through `DatasetQueryBackend` and collect
results through `QueryResultCollector`. Influx latest-timestamp batching is an internal
backend helper; IoTDB column normalization belongs to its cursor implementation.
`DatasetAdministrationBackend` executes native mutations and dimension lookups directly.
Deletion bounds are exclusive milliseconds; absent bounds are omitted instead of using
synthetic dates. Influx deletion literals retain their millisecond suffix to avoid Java
nanosecond multiplication overflow. Mutation errors are checked across all statements.

Latest-timestamp lookups use the same first-countable-field selection as metadata counts,
excluding dimension/tag properties. The Influx batch query uses `LAST(field)`; the generic
fallback selects only that field with descending time order, a one-row limit, and exclusive
`0 < time < now` bounds. These timestamps are intentionally approximate when events omit
the selected field. Datasets without an eligible field return zero without a wildcard query.
