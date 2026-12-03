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

package org.apache.streampipes.manager.endpoint;

import org.apache.streampipes.model.Tuple2;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class InMemoryEndpointResolutionStorage implements IEndpointResolutionStorage {

  final Map<String, EndpointResolutionResult> documents = new LinkedHashMap<>();
  private int revision;

  @Override
  public List<EndpointResolutionResult> findAll() {
    return new ArrayList<>(documents.values());
  }

  @Override
  public List<EndpointResolutionResult> findByIdPrefix(String prefix) {
    return documents.values().stream()
        .filter(result -> result.getElementId().startsWith(prefix))
        .toList();
  }

  @Override
  public Tuple2<Boolean, String> persist(EndpointResolutionResult element) {
    if (documents.containsKey(element.getElementId())) {
      throw new IllegalStateException("Document exists: " + element.getElementId());
    }
    element.setRev(String.valueOf(++revision));
    documents.put(element.getElementId(), element);
    return new Tuple2<>(true, element.getElementId());
  }

  @Override
  public EndpointResolutionResult getElementById(String id) {
    return documents.get(id);
  }

  @Override
  public EndpointResolutionResult updateElement(EndpointResolutionResult element) {
    var existing = documents.get(element.getElementId());
    if (existing == null || !existing.getRev().equals(element.getRev())) {
      throw new IllegalStateException("Conflict for " + element.getElementId());
    }
    element.setRev(String.valueOf(++revision));
    documents.put(element.getElementId(), element);
    return element;
  }

  @Override
  public void deleteElement(EndpointResolutionResult element) {
    documents.remove(element.getElementId());
  }
}
