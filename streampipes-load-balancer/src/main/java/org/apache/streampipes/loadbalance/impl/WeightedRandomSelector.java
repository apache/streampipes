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

import org.apache.streampipes.loadbalance.ExtensionServiceSelector;
import org.apache.streampipes.model.base.InvocableStreamPipesEntity;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.Function;

/**
 * Prefer lower reported weights. Use registration weights only if no candidate has a usable report.
 */
public class WeightedRandomSelector implements ExtensionServiceSelector {

  private final ServiceWeightCache weights;
  private final DoubleSupplier random;

  public WeightedRandomSelector() {
    this(Clock.systemUTC(), () -> ThreadLocalRandom.current().nextDouble());
  }

  WeightedRandomSelector(Clock clock, DoubleSupplier random) {
    this.weights = new ServiceWeightCache(clock);
    this.random = random;
  }

  @Override
  public SpServiceRegistration select(List<SpServiceRegistration> availableServices,
                                      List<String> labels) {
    if (availableServices == null || availableServices.isEmpty()) {
      throw new IllegalArgumentException("Available services list cannot be null or empty");
    }

    if (labels != null && !labels.isEmpty()) {
      var affinityServices = availableServices.stream()
          .filter(service -> service.getLabels() != null && service.getLabels().stream().anyMatch(labels::contains))
          .toList();
      if (!affinityServices.isEmpty()) {
        return selectWeighted(affinityServices);
      }
    }
    return selectWeighted(availableServices);
  }

  private SpServiceRegistration selectWeighted(List<SpServiceRegistration> candidates) {
    if (candidates.size() == 1) {
      return candidates.getFirst();
    }
    var selected = draw(candidates, weights::get);
    return selected != null ? selected : draw(candidates, service -> OptionalInt.of(service.getWeight()));
  }

  private SpServiceRegistration draw(List<SpServiceRegistration> candidates,
                                     Function<SpServiceRegistration, OptionalInt> weightOf) {
    SpServiceRegistration selected = null;
    double minKey = Double.POSITIVE_INFINITY;
    for (var service : candidates) {
      var weight = weightOf.apply(service);
      if (weight.isEmpty()) {
        continue;
      }
      // Smaller weights favor smaller keys. A zero sample must not win every draw.
      double key = Math.pow(random.getAsDouble(), 1.0 / Math.max(1, weight.getAsInt()));
      if (key < minKey) {
        minKey = key;
        selected = service;
      }
    }
    return selected;
  }

  @Override
  public Map<SpServiceRegistration, List<InvocableStreamPipesEntity>> allocateSinksAndProcessors(List<InvocableStreamPipesEntity> sinksAndProcessors,
                                                                                                 List<SpServiceRegistration> availableServices) {
    return ServiceAllocation.allocate(sinksAndProcessors, availableServices, this::selectWeighted);
  }

  @Override
  public Map<SpServiceRegistration, List<AdapterDescription>> allocateAdapters(List<AdapterDescription> adapters,
                                                                               List<SpServiceRegistration> availableServices) {
    return ServiceAllocation.allocate(adapters, availableServices, this::selectWeighted);
  }

}
