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

import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class ServiceAllocation {

  private ServiceAllocation() {
  }

  static <T> Map<SpServiceRegistration, List<T>> allocate(
      List<T> elements,
      List<SpServiceRegistration> availableServices,
      Function<List<SpServiceRegistration>, SpServiceRegistration> selectService) {
    Map<SpServiceRegistration, List<T>> allocation = new HashMap<>();
    if (elements == null || elements.isEmpty()) {
      return allocation;
    }
    if (availableServices == null || availableServices.isEmpty()) {
      throw new IllegalArgumentException("Available services list cannot be null or empty");
    }

    for (T element : elements) {
      var service = selectService.apply(availableServices);
      allocation.computeIfAbsent(service, key -> new ArrayList<>()).add(element);
    }

    return allocation;
  }
}
