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

package org.apache.streampipes.service.core.migrations;

import org.apache.streampipes.couchdb.client.TypedCollection;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Visits all raw documents of a database in bounded pages, for migrations that rewrite or copy
 * documents. Each page is requested with one extra row, which is the inclusive start of the next
 * page, so that no offset-based scans are needed. Documents may be written while they are visited,
 * as long as their ids do not change.
 */
public final class RawDocumentPages {

  public static final int PAGE_SIZE = 100;

  private RawDocumentPages() {
  }

  /**
   * Calls the action for every document, page by page.
   *
   * @param collection             the raw documents
   * @param includeDesignDocuments whether design documents are visited as well
   * @param action                 called once per document
   */
  public static void forEach(TypedCollection<Map<String, Object>> collection,
                             boolean includeDesignDocuments,
                             Consumer<Map<String, Object>> action) {
    String startId = null;
    do {
      var page = page(collection, includeDesignDocuments, startId);
      page.stream().limit(PAGE_SIZE).forEach(action);
      startId = page.size() > PAGE_SIZE ? (String) page.get(PAGE_SIZE).get("_id") : null;
    } while (startId != null);
  }

  private static List<Map<String, Object>> page(TypedCollection<Map<String, Object>> collection,
                                                boolean includeDesignDocuments,
                                                String startId) {
    var query = collection.allDocs().limit(PAGE_SIZE + 1);
    if (includeDesignDocuments) {
      query.includeDesignDocuments();
    }
    if (startId != null) {
      query.startKey(startId);
    }
    return query.docs();
  }
}
