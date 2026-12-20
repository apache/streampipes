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

import org.apache.streampipes.loadbalance.ExtensionServiceSelector;
import org.apache.streampipes.loadbalance.ServiceLoadCalculator;
import org.apache.streampipes.loadbalance.impl.MinimumLoadSelector;
import org.apache.streampipes.loadbalance.impl.WeightedFirstSelector;
import org.apache.streampipes.loadbalance.impl.WeightedRandomSelector;
import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.graph.DataSinkInvocation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;

class SelectorAllocationTest {

  private final List<ExtensionServiceSelector> selectors =
      List.of(new MinimumLoadSelector(), new WeightedFirstSelector(), new WeightedRandomSelector());

  @Test
  void skipsServiceValidationWhenThereIsNothingToAllocate() {
    for (var selector : selectors) {
      assertEquals(Map.of(), selector.allocateAdapters(List.of(), null));
      assertEquals(Map.of(), selector.allocateAdapters(null, List.of()));
      assertEquals(Map.of(), selector.allocateSinksAndProcessors(List.of(), null));
      assertEquals(Map.of(), selector.allocateSinksAndProcessors(null, List.of()));
    }
  }

  @Test
  void rejectsNonEmptyWorkWithoutAvailableServices() {
    var adapters = List.of(new AdapterDescription());
    List<InvocableStreamPipesEntity> elements = List.of(new DataProcessorInvocation());

    for (var selector : selectors) {
      assertThrows(IllegalArgumentException.class, () -> selector.allocateAdapters(adapters, null));
      assertThrows(IllegalArgumentException.class, () -> selector.allocateAdapters(adapters, List.of()));
      assertThrows(IllegalArgumentException.class, () -> selector.allocateSinksAndProcessors(elements, null));
      assertThrows(IllegalArgumentException.class,
          () -> selector.allocateSinksAndProcessors(elements, List.of()));
    }
  }

  @Test
  void groupsElementsByServiceInInputOrder() {
    var service = new SpServiceRegistration();
    var services = List.of(service);
    var firstAdapter = new AdapterDescription();
    firstAdapter.setElementId("adapter-one");
    var secondAdapter = new AdapterDescription();
    secondAdapter.setElementId("adapter-two");
    var adapters = List.of(firstAdapter, secondAdapter);
    List<InvocableStreamPipesEntity> elements = List.of(new DataProcessorInvocation(), new DataSinkInvocation());

    try (var loadCalculator = mockStatic(ServiceLoadCalculator.class)) {
      loadCalculator.when(() -> ServiceLoadCalculator.calculateLoad(service)).thenReturn(10.0F);

      for (var selector : selectors) {
        assertEquals(Map.of(service, adapters), selector.allocateAdapters(adapters, services));
        assertEquals(Map.of(service, elements), selector.allocateSinksAndProcessors(elements, services));
      }
    }
  }
}
