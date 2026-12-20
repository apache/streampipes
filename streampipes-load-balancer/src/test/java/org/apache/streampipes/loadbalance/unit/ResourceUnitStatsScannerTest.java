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
package org.apache.streampipes.loadbalance.unit;

import org.apache.streampipes.loadbalance.pipeline.ExtensionsLogProvider;
import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.base.NamedStreamPipesEntity;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.loadbalancer.LoadBalanceResourceUnit;
import org.apache.streampipes.model.loadbalancer.LoadBalanceResourceUnitStats;
import org.apache.streampipes.model.monitoring.SpEndpointMonitoringInfo;
import org.apache.streampipes.model.monitoring.SpMetricsEntry;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ResourceUnitStatsScannerTest {

  private static final String FIRST_ID = "resource-unit-stats-test-first";
  private static final String SECOND_ID = "resource-unit-stats-test-second";
  private static final String MISSING_ID = "resource-unit-stats-test-missing";

  @AfterEach
  void removeMetrics() {
    var provider = ExtensionsLogProvider.INSTANCE;
    provider.remove(FIRST_ID);
    provider.remove(SECOND_ID);
    provider.remove(MISSING_ID);
  }

  @Test
  void aggregatesMetricsAcrossPipelineProcessorsAndSinks() {
    var unit = new LoadBalanceResourceUnit<InvocableStreamPipesEntity>();
    populateUnit(unit, new DataProcessorInvocation(), new DataSinkInvocation(), new DataProcessorInvocation());

    assertTotals(unit, ResourceUnitStatsScanner.generateStats(unit));
  }

  @Test
  void aggregatesMetricsAcrossAdapters() {
    var unit = new LoadBalanceResourceUnit<AdapterDescription>();
    populateUnit(unit, new AdapterDescription(), new AdapterDescription(), new AdapterDescription());

    assertTotals(unit, ResourceUnitStatsScanner.generateAdapterStats(unit));
  }

  private <T extends NamedStreamPipesEntity> void populateUnit(LoadBalanceResourceUnit<T> unit,
                                                              T first,
                                                              T second,
                                                              T missing) {
    first.setElementId(FIRST_ID);
    second.setElementId(SECOND_ID);
    missing.setElementId(MISSING_ID);
    unit.addElement(first);
    unit.addElement(second);
    unit.addElement(missing);

    var firstMetrics = new SpMetricsEntry();
    firstMetrics.addInMetrics("source-a", 10L, 1L);
    firstMetrics.addInMetrics("source-a", 20L, 2L);
    firstMetrics.addInMetrics("source-b", 40L, 3L);
    firstMetrics.addOutMetrics(4L, 60L);
    firstMetrics.addOutMetrics(5L, 70L);
    var secondMetrics = new SpMetricsEntry();
    secondMetrics.addInMetrics("source-c", 80L, 6L);
    secondMetrics.addInMetrics("source-c", 100L, 7L);

    var monitoringInfo = new SpEndpointMonitoringInfo(Map.of(),
        Map.of(FIRST_ID, firstMetrics, SECOND_ID, secondMetrics));
    ExtensionsLogProvider.INSTANCE.addMonitoringInfos(monitoringInfo);
    secondMetrics.setMessagesOut(null);
  }

  private <T> void assertTotals(LoadBalanceResourceUnit<T> unit, LoadBalanceResourceUnitStats<T> stats) {
    assertSame(unit, stats.getUnit());
    assertEquals(5.0, stats.getEventRateIn());
    assertEquals(250.0, stats.getEventThroughputIn());
    assertEquals(2.0, stats.getEventRateOut());
    assertEquals(130.0, stats.getEventThroughputOut());
  }
}
