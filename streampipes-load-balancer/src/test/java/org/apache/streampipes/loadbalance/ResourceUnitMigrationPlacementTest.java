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

package org.apache.streampipes.loadbalance;

import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.loadbalancer.LoadBalanceResourceUnit;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceUnitMigrationPlacementTest {

  private static final String PROCESSOR_APP_ID = "org.example.processor";
  private static final String SINK_APP_ID = "org.example.sink";
  private static final String ADAPTER_APP_ID = "org.example.adapter";
  private static final SpServiceTag PROCESSOR_TAG =
      SpServiceUrlProvider.DATA_PROCESSOR.getServiceTag(PROCESSOR_APP_ID);
  private static final SpServiceTag SINK_TAG = SpServiceUrlProvider.DATA_SINK.getServiceTag(SINK_APP_ID);
  private static final SpServiceTag ADAPTER_TAG = SpServiceUrlProvider.ADAPTER.getServiceTag(ADAPTER_APP_ID);
  private static final SpServiceTag EDGE = SpServiceTag.create(SpServiceTagPrefix.CUSTOM, "edge");

  @Test
  void unitMovesOnlyToAServiceWhichProvidesAllItsElements() {
    var unit = unit(processor(), sink(Set.of()));

    assertTrue(ResourceUnitMigration.canRunOn(unit, service(PROCESSOR_TAG, SINK_TAG)));
    assertFalse(ResourceUnitMigration.canRunOn(unit, service(PROCESSOR_TAG)));
  }

  @Test
  void restrictedElementKeepsItsUnitOffServicesWithoutTheTag() {
    var unit = unit(processor(), sink(Set.of(EDGE)));

    assertFalse(ResourceUnitMigration.canRunOn(unit, service(PROCESSOR_TAG, SINK_TAG)));
    assertTrue(ResourceUnitMigration.canRunOn(unit, service(PROCESSOR_TAG, SINK_TAG, EDGE)));
  }

  @Test
  void restrictedAdapterStaysOffServicesWithoutTheTag() {
    var adapter = new AdapterDescription();
    adapter.setAppId(ADAPTER_APP_ID);
    adapter.getDeploymentConfiguration().setDesiredServiceTags(Set.of(EDGE));
    var unit = new LoadBalanceResourceUnit<AdapterDescription>();
    unit.addElement(adapter);

    assertFalse(ResourceUnitMigration.canRunOn(unit, service(ADAPTER_TAG)));
    assertTrue(ResourceUnitMigration.canRunOn(unit, service(ADAPTER_TAG, EDGE)));
  }

  private static LoadBalanceResourceUnit<InvocableStreamPipesEntity> unit(InvocableStreamPipesEntity... elements) {
    var unit = new LoadBalanceResourceUnit<InvocableStreamPipesEntity>();
    Arrays.stream(elements).forEach(unit::addElement);
    return unit;
  }

  private static DataProcessorInvocation processor() {
    var processor = new DataProcessorInvocation();
    processor.setAppId(PROCESSOR_APP_ID);
    return processor;
  }

  private static DataSinkInvocation sink(Set<SpServiceTag> desiredTags) {
    var sink = new DataSinkInvocation();
    sink.setAppId(SINK_APP_ID);
    sink.getDeploymentConfiguration().setDesiredServiceTags(desiredTags);
    return sink;
  }

  private static SpServiceRegistration service(SpServiceTag... tags) {
    var service = new SpServiceRegistration();
    service.setSvcId("service");
    service.setTags(new HashSet<>(Arrays.asList(tags)));
    return service;
  }
}
