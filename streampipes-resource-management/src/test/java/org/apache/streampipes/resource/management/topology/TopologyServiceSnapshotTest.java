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

package org.apache.streampipes.resource.management.topology;

import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TopologyServiceSnapshotTest {

  private final AtomicInteger builds = new AtomicInteger();
  private final MutableClock clock = new MutableClock();
  private final TopologyService service = new TopologyService(
      List.of(countingContributor()), List::of, Duration.ofSeconds(30), clock);

  @Test
  void shouldShareOneBuildBetweenGraphAndImpactQueries() {
    service.graph(TopologyQuery.all());
    service.graph(TopologyQuery.all());
    service.impact("adapter:a1", TopologyDirection.DOWN, 0);

    assertEquals(1, builds.get());
  }

  @Test
  void shouldBuildAgainAfterInvalidationOrExpiry() {
    service.graph(TopologyQuery.all());
    service.invalidate();
    service.graph(TopologyQuery.all());
    assertEquals(2, builds.get());

    clock.advance(Duration.ofSeconds(29));
    service.graph(TopologyQuery.all());
    assertEquals(2, builds.get());

    clock.advance(Duration.ofSeconds(1));
    service.graph(TopologyQuery.all());
    assertEquals(3, builds.get());
  }

  @Test
  void shouldNotKeepABuildThatOverlappedWithAnInvalidation() {
    var self = new AtomicReference<TopologyService>();
    var invalidating = new TopologyService(List.of(new TopologyContributor() {
      @Override
      public List<TopologyNodeType> nodeTypes() {
        return List.of(ADAPTER);
      }

      @Override
      public TopologyContribution contribute() {
        if (builds.incrementAndGet() == 1) {
          // a change arrives while the first build reads the resources
          self.get().invalidate();
        }
        return TopologyContribution.nodes(List.of(adapter()));
      }
    }), List::of, Duration.ofSeconds(30), clock);
    self.set(invalidating);

    invalidating.graph(TopologyQuery.all());
    invalidating.graph(TopologyQuery.all());
    invalidating.graph(TopologyQuery.all());

    assertEquals(2, builds.get());
  }

  @Test
  void shouldBuildOnceForConcurrentQueries() throws Exception {
    var start = new CountDownLatch(1);
    var executor = Executors.newFixedThreadPool(4);
    try {
      for (var i = 0; i < 4; i++) {
        executor.submit(() -> {
          start.await();
          return service.graph(TopologyQuery.all());
        });
      }
      start.countDown();
      executor.shutdown();
      assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
    } finally {
      executor.shutdownNow();
    }

    assertEquals(1, builds.get());
  }

  private TopologyContributor countingContributor() {
    return new TopologyContributor() {
      @Override
      public List<TopologyNodeType> nodeTypes() {
        return List.of(ADAPTER);
      }

      @Override
      public TopologyContribution contribute() {
        builds.incrementAndGet();
        return TopologyContribution.nodes(List.of(adapter()));
      }
    };
  }

  private static TopologyNode adapter() {
    return new TopologyNode("adapter:a1", ADAPTER.id(), "a1", "a1", TopologyNodeStatus.NONE, List.of(), Map.of());
  }

  private static final class MutableClock extends Clock {

    private Instant now = Instant.parse("2026-12-01T10:00:00Z");

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
