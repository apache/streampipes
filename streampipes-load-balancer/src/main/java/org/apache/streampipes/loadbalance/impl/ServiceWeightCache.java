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
package org.apache.streampipes.loadbalance.impl;

import org.apache.streampipes.loadbalance.service.ExtensionsServiceReportExecutor;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.OptionalInt;

/**
 * Cache the reported weight per service endpoint for weighted random selection.
 * A failed refresh delays the next request without extending the lifetime of the last sample.
 */
final class ServiceWeightCache {

  private static final Logger LOG = LoggerFactory.getLogger(ServiceWeightCache.class);
  private static final Duration REFRESH_INTERVAL = Duration.ofSeconds(30);
  private static final Duration MAX_SAMPLE_AGE = Duration.ofMinutes(2);
  private static final int MAX_ENTRIES = 1024;

  private final Clock clock;
  private final LinkedHashMap<ServiceKey, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

  ServiceWeightCache(Clock clock) {
    this.clock = clock;
  }

  OptionalInt get(SpServiceRegistration service) {
    var key = new ServiceKey(service.getSvcId(), service.getServiceUrl());
    Entry entry;
    synchronized (entries) {
      entry = entries.computeIfAbsent(key, ignored -> new Entry());
      if (entries.size() > MAX_ENTRIES) {
        entries.pollFirstEntry();
      }
    }
    // Keep network requests outside the map lock so unrelated services can refresh concurrently.
    return entry.get(service, clock);
  }

  private record ServiceKey(String serviceId, String url) {
  }

  private static final class Entry {
    private Instant refreshAt = Instant.MIN;
    private Instant expiresAt = Instant.MIN;
    private int weight;

    synchronized OptionalInt get(SpServiceRegistration service, Clock clock) {
      if (!clock.instant().isBefore(refreshAt)) {
        try {
          var report = ExtensionsServiceReportExecutor.getServiceLoadDataReport(service);
          if (report != null && report.isComplete()) {
            var sampledAt = Instant.ofEpochMilli(report.getCurrent().getTimestamp());
            var now = clock.instant();
            var expiry = (sampledAt.isAfter(now) ? now : sampledAt).plus(MAX_SAMPLE_AGE);
            if (!expiry.isBefore(expiresAt)) {
              weight = report.getWeight();
              expiresAt = expiry;
            }
          }
        } catch (RuntimeException e) {
          LOG.warn("Could not fetch load weight for service {}", service.getSvcId(), e);
        }
        refreshAt = clock.instant().plus(REFRESH_INTERVAL);
      }
      return clock.instant().isBefore(expiresAt) ? OptionalInt.of(weight) : OptionalInt.empty();
    }
  }
}
