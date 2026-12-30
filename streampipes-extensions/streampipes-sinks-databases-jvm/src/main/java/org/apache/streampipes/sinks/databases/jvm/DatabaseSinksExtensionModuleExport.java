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

package org.apache.streampipes.sinks.databases.jvm;

import org.apache.streampipes.extensions.api.connect.StreamPipesAdapter;
import org.apache.streampipes.extensions.api.declarer.IExtensionModuleExport;
import org.apache.streampipes.extensions.api.migration.IModelMigrator;
import org.apache.streampipes.extensions.api.pe.IStreamPipesPipelineElement;
import org.apache.streampipes.sinks.databases.jvm.couchdb.CouchDbSink;
import org.apache.streampipes.sinks.databases.jvm.ditto.DittoSink;
import org.apache.streampipes.sinks.databases.jvm.iotdb.IotDbSink;
import org.apache.streampipes.sinks.databases.jvm.iotdbtable.IotDbTableSink;
import org.apache.streampipes.sinks.databases.jvm.milvus.MilvusSink;
import org.apache.streampipes.sinks.databases.jvm.parquet.ParquetSink;
import org.apache.streampipes.sinks.databases.jvm.postgresql.PostgreSqlSink;
import org.apache.streampipes.sinks.databases.jvm.postgresql.migration.PostgreSqlSinkMigrationV1;
import org.apache.streampipes.sinks.databases.jvm.qdrant.QdrantSink;
import org.apache.streampipes.sinks.databases.jvm.redis.RedisSink;
import org.apache.streampipes.sinks.databases.jvm.tsfile.TsFileSink;

import java.util.Collections;
import java.util.List;

public class DatabaseSinksExtensionModuleExport implements IExtensionModuleExport {
  @Override
  public List<StreamPipesAdapter> adapters() {
    return Collections.emptyList();
  }

  @Override
  public List<IStreamPipesPipelineElement<?>> pipelineElements() {
    return List.of(
        new CouchDbSink(),
        new PostgreSqlSink(),
        new IotDbSink(),
        new IotDbTableSink(),
        new DittoSink(),
        new RedisSink(),
        new MilvusSink(),
        new QdrantSink(),
        new TsFileSink(),
        new ParquetSink());
  }

  @Override
  public List<IModelMigrator<?, ?>> migrators() {
    return List.of(new PostgreSqlSinkMigrationV1());
  }
}
