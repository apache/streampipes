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
import org.apache.streampipes.extensions.api.extractor.IDataSinkParameterExtractor;
import org.apache.streampipes.extensions.api.pe.IStreamPipesDataSink;
import org.apache.streampipes.extensions.api.pe.config.IDataSinkConfiguration;
import org.apache.streampipes.extensions.api.pe.context.EventSinkRuntimeContext;
import org.apache.streampipes.extensions.api.pe.param.IDataSinkParameters;
import org.apache.streampipes.model.DataSinkType;
import org.apache.streampipes.model.extensions.ExtensionAssetType;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.runtime.field.AbstractField;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.sdk.builder.DataSinkBuilder;
import org.apache.streampipes.sdk.builder.StreamRequirementsBuilder;
import org.apache.streampipes.sdk.builder.sink.DataSinkConfiguration;
import org.apache.streampipes.sdk.helpers.EpRequirements;
import org.apache.streampipes.sdk.helpers.Labels;
import org.apache.streampipes.sdk.helpers.Locales;

import org.apache.iotdb.isession.pool.ITableSessionPool;
import org.apache.iotdb.session.pool.TableSessionPoolBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Stores events in an existing table of an Apache IoTDB database using the table model.
 */
public class IotDbTableSink implements IStreamPipesDataSink {

  private static final Logger LOG = LoggerFactory.getLogger(IotDbTableSink.class);

  public static final String ID = "org.apache.streampipes.sinks.databases.jvm.iotdbtable";

  static final String HOST_KEY = "db_host";
  static final String PORT_KEY = "db_port";
  static final String USER_KEY = "db_user";
  static final String PASSWORD_KEY = "db_password";
  static final String DATABASE_KEY = "db_database";
  static final String TABLE_KEY = "db_table";
  static final String BATCH_SIZE_KEY = "batch_size";
  static final String FLUSH_INTERVAL_KEY = "flush_interval";
  static final String TIMESTAMP_MAPPING_KEY = "timestamp_mapping";
  static final String TAG_MAPPING_KEY = "tag_mapping";
  static final String ATTRIBUTE_MAPPING_KEY = "attribute_mapping";

  private IotDbTableWriter writer;
  private ScheduledExecutorService flushScheduler;
  private String timestampSelector;
  private IotDbTableSchema schema;

  @Override
  public IDataSinkConfiguration declareConfig() {
    return DataSinkConfiguration.create(
        IotDbTableSink::new,
        DataSinkBuilder
            .create(ID, 0)
            .withLocales(Locales.EN)
            .withAssets(ExtensionAssetType.DOCUMENTATION, ExtensionAssetType.ICON)
            .category(DataSinkType.DATABASE)
            .requiredStream(
                StreamRequirementsBuilder.create()
                    .requiredPropertyWithUnaryMapping(
                        EpRequirements.timestampReq(),
                        Labels.withId(TIMESTAMP_MAPPING_KEY),
                        PropertyScope.NONE)
                    .requiredPropertyWithNaryMapping(
                        EpRequirements.anyProperty(),
                        Labels.withId(TAG_MAPPING_KEY),
                        PropertyScope.NONE)
                    .requiredPropertyWithNaryMapping(
                        EpRequirements.anyProperty(),
                        Labels.withId(ATTRIBUTE_MAPPING_KEY),
                        PropertyScope.NONE)
                    .build())
            .requiredTextParameter(Labels.withId(HOST_KEY))
            .requiredIntegerParameter(Labels.withId(PORT_KEY), 6667)
            .requiredTextParameter(Labels.withId(USER_KEY), "root")
            .requiredSecret(Labels.withId(PASSWORD_KEY))
            .requiredTextParameter(Labels.withId(DATABASE_KEY))
            .requiredTextParameter(Labels.withId(TABLE_KEY))
            .requiredIntegerParameter(Labels.withId(BATCH_SIZE_KEY), 100)
            .requiredIntegerParameter(Labels.withId(FLUSH_INTERVAL_KEY), 1000)
            .build());
  }

  @Override
  public void onPipelineStarted(IDataSinkParameters parameters, EventSinkRuntimeContext runtimeContext) {
    IDataSinkParameterExtractor extractor = parameters.extractor();
    String host = extractor.singleValueParameter(HOST_KEY, String.class);
    int port = extractor.singleValueParameter(PORT_KEY, Integer.class);
    String user = extractor.singleValueParameter(USER_KEY, String.class);
    String password = extractor.secretValue(PASSWORD_KEY);
    String database = extractor.singleValueParameter(DATABASE_KEY, String.class).trim();
    String table = extractor.singleValueParameter(TABLE_KEY, String.class).trim();
    int batchSize = extractor.singleValueParameter(BATCH_SIZE_KEY, Integer.class);
    int flushInterval = extractor.singleValueParameter(FLUSH_INTERVAL_KEY, Integer.class);
    if (database.isEmpty() || table.isEmpty()) {
      throw new SpRuntimeException("Database and table must not be empty");
    }
    if (flushInterval < 0) {
      throw new SpRuntimeException("Flush interval must not be negative");
    }

    timestampSelector = extractor.mappingPropertyValue(TIMESTAMP_MAPPING_KEY);
    schema = IotDbTableSchema.from(
        parameters.getModel().getInputStreams().get(0).getEventSchema().getEventProperties(),
        runtimeName(timestampSelector),
        extractor.mappingPropertyValues(TAG_MAPPING_KEY).stream().map(IotDbTableSink::runtimeName).toList(),
        extractor.mappingPropertyValues(ATTRIBUTE_MAPPING_KEY).stream().map(IotDbTableSink::runtimeName).toList());
    if (!schema.getIgnoredProperties().isEmpty()) {
      LOG.warn("Nested and list properties are not written to IoTDB: {}", schema.getIgnoredProperties());
    }

    ITableSessionPool pool = createSessionPool(host, port, user, password, database);
    try {
      writer = new IotDbTableWriter(pool, schema, table, batchSize);
    } catch (RuntimeException e) {
      pool.close();
      throw e;
    }

    if (flushInterval > 0) {
      flushScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "iotdb-table-sink-flush");
        thread.setDaemon(true);
        return thread;
      });
      flushScheduler.scheduleWithFixedDelay(this::flushQuietly, flushInterval, flushInterval, TimeUnit.MILLISECONDS);
    }
  }

  protected ITableSessionPool createSessionPool(String host, int port, String user, String password, String database) {
    return new TableSessionPoolBuilder()
        .nodeUrls(List.of(host + ":" + port))
        .user(user)
        .password(password)
        .database(database)
        .maxSize(2)
        .build();
  }

  @Override
  public void onEvent(Event event) {
    if (event == null) {
      return;
    }
    AbstractField<?> timestampField = event.getFieldBySelector(timestampSelector);
    if (timestampField == null || timestampField.getRawValue() == null) {
      LOG.warn("Skipping event without timestamp");
      return;
    }
    long timestamp = timestampField.getAsPrimitive().getAsLong();
    writer.write(timestamp, event.getRaw());
  }

  @Override
  public void onPipelineStopped() {
    if (flushScheduler != null) {
      flushScheduler.shutdownNow();
      flushScheduler = null;
    }
    if (writer != null) {
      try {
        writer.close();
      } finally {
        writer = null;
      }
    }
  }

  private void flushQuietly() {
    try {
      IotDbTableWriter current = writer;
      if (current != null) {
        current.flush();
      }
    } catch (RuntimeException e) {
      LOG.error("Scheduled flush to IoTDB failed", e);
    }
  }

  static String runtimeName(String selector) {
    if (selector == null) {
      return null;
    }
    String[] parts = selector.split("::");
    if (parts.length != 2) {
      throw new SpRuntimeException("Only top-level properties are supported, got selector " + selector);
    }
    return parts[1];
  }
}
