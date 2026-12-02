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

package org.apache.streampipes.storage.couchdb.impl.topology;

import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;
import org.apache.streampipes.storage.couchdb.CouchDbStores;
import org.apache.streampipes.storage.couchdb.impl.core.DefaultCrudStorage;

import java.util.List;

public class EndpointResolutionStorageImpl extends DefaultCrudStorage<EndpointResolutionResult>
    implements IEndpointResolutionStorage {

  static final String DB_NAME = "endpoint-resolutions";

  private static final String ID_RANGE_END = "\ufff0";

  public EndpointResolutionStorageImpl(CouchDbStores stores) {
    super(stores.gson(DB_NAME), EndpointResolutionResult.class);
  }

  /**
   * Reads the id range {@code [prefix, prefix + U+FFF0]} of {@code _all_docs}, which covers every id
   * starting with the prefix.
   */
  @Override
  public List<EndpointResolutionResult> findByIdPrefix(String prefix) {
    return collection(EndpointResolutionResult.class)
        .allDocs()
        .startKey(prefix)
        .endKey(prefix + ID_RANGE_END)
        .docs();
  }
}
