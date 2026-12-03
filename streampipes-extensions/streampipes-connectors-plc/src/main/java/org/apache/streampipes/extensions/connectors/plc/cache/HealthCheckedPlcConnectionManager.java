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
import org.apache.plc4x.java.api.PlcConnectionManager;
import org.apache.plc4x.java.api.authentication.PlcAuthentication;
import org.apache.plc4x.java.api.exceptions.PlcConnectionException;
import org.apache.plc4x.java.utils.cache.PlcConnectionCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Discards cached PLC connections that are no longer usable.
 *
 * <p>The PLC4X cache only replaces a connection when a request fails exceptionally or when it was
 * idle long enough to be pinged. Some drivers (e.g. S7) report a broken transport as a regular
 * response in which every tag is {@code INTERNAL_ERROR}, and adapters polling a shared connection
 * keep it from ever going idle, so a dead connection would be leased out indefinitely. This
 * manager checks {@link PlcConnection#isConnected()} on every lease and evicts a connection whose
 * lease reported such a failure.
 *
 * <p>Evictions are tracked per connection string with a generation counter: a lease only evicts
 * if no eviction happened since it was handed out, so several adapters noticing the same failure
 * do not tear down the replacement connection one of them already established.
 */
public class HealthCheckedPlcConnectionManager implements PlcConnectionManager {

  private static final Logger LOG = LoggerFactory.getLogger(HealthCheckedPlcConnectionManager.class);

  private final PlcConnectionCache cache;
  private final Map<String, AtomicLong> generations = new ConcurrentHashMap<>();

  public HealthCheckedPlcConnectionManager(PlcConnectionCache cache) {
    this.cache = cache;
  }

  @Override
  public PlcConnection getConnection(String url) throws PlcConnectionException {
    return getConnection(url, null);
  }

  @Override
  public PlcConnection getConnection(String url,
                                     PlcAuthentication authentication) throws PlcConnectionException {
    long generation = generation(url).get();
    var lease = lease(url, authentication);
    if (!lease.isConnected()) {
      closeQuietly(lease);
      evict(url, generation, "the transport is closed");
      generation = generation(url).get();
      lease = lease(url, authentication);
    }
    long leaseGeneration = generation;
    return new MonitoredPlcConnection(lease, reason -> evict(url, leaseGeneration, reason));
  }

  @Override
  public void close() {
    cache.close();
  }

  private PlcConnection lease(String url,
                              PlcAuthentication authentication) throws PlcConnectionException {
    return authentication == null ? cache.getConnection(url) : cache.getConnection(url, authentication);
  }

  void evict(String url,
             long leaseGeneration,
             String reason) {
    if (generation(url).compareAndSet(leaseGeneration, leaseGeneration + 1)) {
      // The connection string can contain credentials, so only the protocol is logged.
      LOG.warn("Discarding cached {} connection because {}; the next read reconnects.", protocol(url), reason);
      cache.removeCachedConnection(url);
    }
  }

  private AtomicLong generation(String url) {
    return generations.computeIfAbsent(url, key -> new AtomicLong());
  }

  private static String protocol(String url) {
    int separator = url.indexOf(':');
    return separator > 0 ? url.substring(0, separator) : "PLC";
  }

  private static void closeQuietly(PlcConnection connection) {
    try {
      connection.close();
    } catch (Exception e) {
      LOG.debug("Could not return PLC connection lease", e);
    }
  }
}
