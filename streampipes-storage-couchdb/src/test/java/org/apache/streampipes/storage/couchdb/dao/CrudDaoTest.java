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

package org.apache.streampipes.storage.couchdb.dao;

import org.apache.streampipes.model.dataset.DatasetMetadata;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CrudDaoTest {

  // Without a store every request to CouchDB fails, so a result proves that none was made.
  private final CrudDao dao = new CrudDao(null);

  @Test
  void missingAndReservedIdsFindNothingWithoutAskingCouchDb() {
    List<String> ids = Arrays.asList(
        null, "", "_all_docs", "_changes", "_security", "_design/measurement", "_local/doc");

    ids.forEach(id -> assertEquals(Optional.empty(), dao.find(id, DatasetMetadata.class)));
  }

  @Test
  void reservedIdIsNullForCallersThatExpectNull() {
    assertNull(dao.findWithNullIfEmpty("_all_docs", DatasetMetadata.class));
  }
}
