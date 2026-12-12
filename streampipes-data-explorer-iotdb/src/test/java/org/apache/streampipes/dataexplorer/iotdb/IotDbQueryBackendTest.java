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

package org.apache.streampipes.dataexplorer.iotdb;

import org.apache.streampipes.dataexplorer.api.query.QuerySpec;
import org.apache.streampipes.model.dataset.DatasetMetadata;

import org.apache.iotdb.isession.pool.SessionDataSetWrapper;
import org.apache.iotdb.session.pool.SessionPool;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IotDbQueryBackendTest {

  @Test
  void queriesUseTheStorageName() throws Exception {
    var pool = mock(SessionPool.class);
    when(pool.executeQueryStatement(anyString())).thenReturn(mock(SessionDataSetWrapper.class));
    var dataset = new DatasetMetadata();
    dataset.setMeasureName("logical");
    dataset.setStorageName("physical");

    new IotDbQueryBackend(pool).open(dataset, QuerySpec.builder().select("value").build());

    var sql = ArgumentCaptor.forClass(String.class);
    verify(pool).executeQueryStatement(sql.capture());
    assertTrue(sql.getValue().contains(IotDbQueryCompiler.datasetPath("physical")));
    assertFalse(sql.getValue().contains("logical"));
  }
}
