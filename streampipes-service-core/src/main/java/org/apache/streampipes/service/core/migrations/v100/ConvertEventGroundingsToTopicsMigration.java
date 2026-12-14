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

package org.apache.streampipes.service.core.migrations.v100;

import org.apache.streampipes.couchdb.client.CouchDatabase;
import org.apache.streampipes.couchdb.client.TypedCollection;
import org.apache.streampipes.couchdb.client.exception.CouchDbException;
import org.apache.streampipes.service.core.migrations.Migration;
import org.apache.streampipes.service.core.migrations.RawDocumentPages;
import org.apache.streampipes.storage.couchdb.CouchDbStores;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Converts stored event groundings to topics only. The broker connection is no longer part of
 * a grounding: every service connects to the deployment's internal broker.
 *
 * <p>Documents are rewritten in place, page by page. Documents that are not converted yet stay
 * readable, so a failed run leaves no broken state: it is retried on the next start, and a marker
 * document records completion.
 */
public class ConvertEventGroundingsToTopicsMigration implements Migration {

  private static final Logger LOG = LoggerFactory.getLogger(ConvertEventGroundingsToTopicsMigration.class);

  static final List<String> DATABASES = List.of(
      "adapterdescription",
      "adapterinstance",
      "data-stream",
      "data-processor",
      "data-sink",
      "pipeline");
  static final String MARKER_DATABASE = "general-configuration";
  static final String MARKER_ID = "migration:topic-only-event-groundings";

  private final CouchDbStores stores;

  public ConvertEventGroundingsToTopicsMigration(CouchDbStores stores) {
    this.stores = stores;
  }

  @Override
  public boolean shouldExecute() {
    return !markerCollection().exists(MARKER_ID);
  }

  @Override
  public void executeMigration() throws IOException {
    try {
      for (var name : DATABASES) {
        var database = stores.server().database(name);
        if (database.exists()) {
          convertDatabase(database);
        }
      }
      markerCollection().upsert(Map.of(
          "_id", MARKER_ID,
          "completedAt", Instant.now().toString()));
    } catch (CouchDbException e) {
      throw new IOException("Could not convert stored event groundings to topics", e);
    }
  }

  @Override
  public String getDescription() {
    return "Convert stored event groundings to topics only";
  }

  private void convertDatabase(CouchDatabase database) {
    var collection = database.raw();
    var converted = new AtomicLong();
    RawDocumentPages.forEach(collection, false, document -> {
      if (TopicOnlyEventGroundings.convert(document)) {
        collection.update(document);
        converted.incrementAndGet();
      }
    });
    LOG.info("Converted event groundings of {} documents in '{}'", converted.get(), database.name());
  }

  private TypedCollection<Map<String, Object>> markerCollection() {
    return stores.database(MARKER_DATABASE).raw();
  }
}
