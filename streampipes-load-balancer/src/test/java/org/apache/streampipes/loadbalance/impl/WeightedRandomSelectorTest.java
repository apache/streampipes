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
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.loadbalancer.ServiceLoadDataReport;
import org.apache.streampipes.model.loadbalancer.Usage;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WeightedRandomSelectorTest {

  private final Clock clock = mock(Clock.class);
  private final SpServiceRegistration first = service("first");
  private final SpServiceRegistration second = service("second");
  private final List<SpServiceRegistration> services = List.of(first, second);
  private final WeightedRandomSelector selector = new WeightedRandomSelector(clock, () -> 0.5);

  @AfterEach
  void resetFetcher() {
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> null);
  }

  @Test
  void followsChangingReportsWithEqualRegistrationWeights() throws IOException {
    var busy = report(80);
    var idle = report(10);
    var calls = new AtomicInteger();
    atSecond(0);
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> {
      calls.incrementAndGet();
      if (clock.instant().equals(Instant.EPOCH)) {
        return service == first ? busy : idle;
      }
      return service == first ? idle : busy;
    });

    assertSame(second, selector.select(services, List.of()));
    atSecond(29);
    var adapters = List.of(new AdapterDescription(), new AdapterDescription());
    assertEquals(adapters, selector.allocateAdapters(adapters, services).get(second));
    var processor = new DataProcessorInvocation();
    assertEquals(List.of(processor), selector.allocateSinksAndProcessors(List.of(processor), services).get(second));
    assertEquals(2, calls.get());

    atSecond(30);
    assertSame(first, selector.select(services, List.of()));
    assertEquals(4, calls.get());
    assertEquals(1, first.getWeight());
    assertEquals(1, second.getWeight());
  }

  @Test
  void ignoresMissingReportsAndExpiresLastGoodSampleDespiteFailedRefreshes() throws IOException {
    var busy = report(80);
    var calls = new AtomicInteger();
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> {
      calls.incrementAndGet();
      if (service == first) {
        return "{}";
      }
      if (clock.instant().equals(Instant.EPOCH)) {
        return busy;
      }
      throw new IOException("no report");
    });

    atSecond(0);
    assertSame(second, selector.select(services, List.of()));
    atSecond(30);
    assertSame(second, selector.select(services, List.of()));
    atSecond(31);
    assertSame(second, selector.select(services, List.of()));
    assertEquals(4, calls.get());
    atSecond(119);
    assertSame(second, selector.select(services, List.of()));
    atSecond(120);
    assertSame(first, selector.select(services, List.of()));
  }

  @Test
  void repeatedReportsDoNotExtendTheLifetimeOfAnOldSample() throws IOException {
    var idle = report(10);
    var busy = report(80);
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> service == first ? busy : idle);
    atSecond(0);
    assertSame(second, selector.select(services, List.of()));
    atSecond(120);
    assertSame(first, selector.select(services, List.of()));
  }

  @Test
  void fallsBackToRegistrationWeightsWhenNoReportIsUsable() {
    atSecond(0);
    first.setWeight(9);
    second.setWeight(1);
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> service == first ? null : "invalid json");

    assertSame(second, selector.select(services, List.of()));
  }

  @Test
  void treatsZeroAsMinimumWeightWithoutMakingSelectionDeterministic() throws IOException {
    atSecond(0);
    var zero = report(0);
    var one = report(1);
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> service == first ? zero : one);
    var draws = new ArrayDeque<>(List.of(0.9, 0.1, 0.1, 0.9));
    var varying = new WeightedRandomSelector(clock, draws::removeFirst);

    assertSame(second, varying.select(services, List.of()));
    assertSame(first, varying.select(services, List.of()));
  }

  @Test
  void appliesAffinityBeforeFetchingAndSkipsRequestsForSingleCandidate() throws IOException {
    atSecond(0);
    var idle = report(10);
    var busy = report(80);
    second.setLabels(Set.of("west"));
    var calls = new AtomicInteger();
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> {
      calls.incrementAndGet();
      return service == first ? idle : busy;
    });

    assertSame(second, selector.select(services, List.of("west")));
    assertEquals(0, calls.get());
    assertSame(first, selector.select(services, List.of("east")));
    assertEquals(2, calls.get());
  }

  @Test
  void doesNotReuseWeightAfterEndpointChanges() throws IOException {
    atSecond(0);
    var idle = report(10);
    var busy = report(80);
    ExtensionsServiceReportExecutor.setServiceReportFetcher(service -> {
      if (service == second) {
        return busy;
      }
      return service.getPort() == 8090 ? idle : null;
    });

    assertSame(first, selector.select(services, List.of()));
    first.setPort(9090);
    assertSame(second, selector.select(services, List.of()));
  }

  private void atSecond(long seconds) {
    when(clock.instant()).thenReturn(Instant.ofEpochSecond(seconds));
  }

  private static SpServiceRegistration service(String id) {
    var service = new SpServiceRegistration();
    service.setSvcId(id);
    service.setHost(id);
    service.setPort(8090);
    return service;
  }

  private static String report(int load) throws IOException {
    var snapshot = new ServiceLoadDataReport.ResourceSnapshot(new Usage(load, 100), new Usage(load, 100));
    snapshot.setTimestamp(0);
    var report = new ServiceLoadDataReport(snapshot, 0);
    report.calculateWeight();
    return JacksonSerializer.getObjectMapper().writeValueAsString(report);
  }
}
