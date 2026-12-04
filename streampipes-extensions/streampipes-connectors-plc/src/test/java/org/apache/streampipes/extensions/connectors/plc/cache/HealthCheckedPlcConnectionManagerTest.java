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

package org.apache.streampipes.extensions.connectors.plc.cache;

import org.apache.plc4x.java.api.PlcConnection;
import org.apache.plc4x.java.api.PlcConnectionFactory;
import org.apache.plc4x.java.api.messages.PlcReadRequest;
import org.apache.plc4x.java.api.messages.PlcReadResponse;
import org.apache.plc4x.java.api.types.PlcResponseCode;
import org.apache.plc4x.java.utils.cache.PlcConnectionCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HealthCheckedPlcConnectionManagerTest {

  private static final String URL = "s7://plc?password=secret";

  private final PlcConnectionFactory factory = mock(PlcConnectionFactory.class);
  private final PlcConnectionCache cache = PlcConnectionCache.getBuilder().withConnectionFactory(factory)
      // Keeps the cache's own idle ping out of these tests, as under continuous polling.
      .withIdlePingThreshold(1, TimeUnit.DAYS)
      .withMaxWaitTime(1, TimeUnit.SECONDS).build();
  private final HealthCheckedPlcConnectionManager manager = new HealthCheckedPlcConnectionManager(cache);

  @AfterEach
  void closeCache() {
    manager.close();
  }

  @Test
  void replacesAConnectionWhoseTransportClosedWhileCached() throws Exception {
    var dead = connection(Map.of("a", PlcResponseCode.OK));
    var fresh = connection(Map.of("a", PlcResponseCode.OK));
    when(factory.getConnection(URL)).thenReturn(dead, fresh);

    read(manager.getConnection(URL));
    when(dead.isConnected()).thenReturn(false);

    try (var lease = manager.getConnection(URL)) {
      assertTrue(lease.isConnected());
    }
    verify(dead).close();
    verify(factory, times(2)).getConnection(URL);
    assertEquals(0, cache.getActiveLeaseCount());
  }

  @Test
  void evictsAConnectionAfterEveryTagReportedInternalError() throws Exception {
    var broken = connection(Map.of("a", PlcResponseCode.INTERNAL_ERROR, "b", PlcResponseCode.INTERNAL_ERROR));
    var fresh = connection(Map.of("a", PlcResponseCode.OK, "b", PlcResponseCode.OK));
    when(factory.getConnection(URL)).thenReturn(broken, fresh);

    read(manager.getConnection(URL));
    verify(broken).close();

    read(manager.getConnection(URL));
    verify(factory, times(2)).getConnection(URL);
    verify(fresh, never()).close();
  }

  @Test
  void keepsAConnectionWhenSomeTagsWereRead() throws Exception {
    var connection = connection(Map.of("a", PlcResponseCode.OK, "b", PlcResponseCode.INTERNAL_ERROR));
    when(factory.getConnection(URL)).thenReturn(connection);

    read(manager.getConnection(URL));
    read(manager.getConnection(URL));

    verify(factory).getConnection(URL);
    verify(connection, never()).close();
  }

  @Test
  void evictsAConnectionWhoseLeaseIsReturnedBeforeTheReadCompleted() throws Exception {
    var stalled = connection(new CompletableFuture<>());
    var fresh = connection(Map.of("a", PlcResponseCode.OK));
    when(factory.getConnection(URL)).thenReturn(stalled, fresh);

    try (var lease = manager.getConnection(URL)) {
      lease.readRequestBuilder().addTagAddress("a", "%I0.0:BOOL").build().execute();
    }

    verify(stalled).close();
    read(manager.getConnection(URL));
    verify(factory, times(2)).getConnection(URL);
  }

  @Test
  void aStaleLeaseDoesNotEvictTheReplacementConnection() throws Exception {
    var first = connection(Map.of("a", PlcResponseCode.OK));
    var replacement = connection(Map.of("a", PlcResponseCode.OK));
    when(factory.getConnection(URL)).thenReturn(first, replacement);

    // Two leases handed out before the first eviction both see generation 0.
    manager.evict(URL, 0, "test");
    read(manager.getConnection(URL));
    manager.evict(URL, 0, "test");

    verify(replacement, never()).close();
    assertEquals(1, cache.getCachedConnectionCount());
  }

  private void read(PlcConnection lease) throws Exception {
    try (lease) {
      lease.readRequestBuilder().addTagAddress("a", "%I0.0:BOOL").build().execute().get(1, TimeUnit.SECONDS);
    }
  }

  private PlcConnection connection(Map<String, PlcResponseCode> codes) {
    var response = mock(PlcReadResponse.class);
    when(response.getTagNames()).thenReturn(new LinkedHashSet<>(List.copyOf(codes.keySet())));
    codes.forEach((tag, code) -> when(response.getResponseCode(tag)).thenReturn(code));
    return connection(CompletableFuture.completedFuture(response));
  }

  private PlcConnection connection(CompletableFuture<PlcReadResponse> result) {
    var connection = mock(PlcConnection.class);
    var builder = mock(PlcReadRequest.Builder.class);
    var request = mock(PlcReadRequest.class);
    when(connection.isConnected()).thenReturn(true);
    when(connection.readRequestBuilder()).thenReturn(builder);
    when(builder.addTagAddress(anyString(), anyString())).thenReturn(builder);
    when(builder.build()).thenReturn(request);
    when(request.execute()).thenAnswer(invocation -> result);
    return connection;
  }
}
