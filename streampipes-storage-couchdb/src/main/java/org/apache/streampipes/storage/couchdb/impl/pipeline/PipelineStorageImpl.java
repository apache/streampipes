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

package org.apache.streampipes.storage.couchdb.impl.pipeline;

import org.apache.streampipes.couchdb.client.design.DesignDocument;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.couchdb.CouchDbStores;
import org.apache.streampipes.storage.couchdb.impl.core.DefaultCrudStorage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

public class PipelineStorageImpl extends DefaultCrudStorage<Pipeline> implements IPipelineStorage {

  private static final String ADAPTER_VIEW = "adapters/used-adapters";
  private static final String ALL_PIPELINES_VIEW = "pipelines/all";

  // Keep the existing CouchDB view name and map function for installed databases.
  private static final String BY_MANAGING_RESOURCE = "by-owner";
  private static final DesignDocument MANAGED_OUTPUTS = DesignDocument.named("managed-outputs")
      .withView(BY_MANAGING_RESOURCE,
      "function(doc) { var owner = doc.managedBy;"
          + " if (owner && owner.resourceType) emit([owner.resourceType, owner.resourceId], null); }");

  public PipelineStorageImpl(CouchDbStores stores) {
    super(stores.gson("pipeline"), Pipeline.class);
  }

  public static boolean isManagingResourceViewCurrent(CouchDbStores stores) {
    return stores.database("pipeline").design().get(MANAGED_OUTPUTS.name())
        .filter(MANAGED_OUTPUTS::sameDefinitionAs).isPresent();
  }

  public static void installManagingResourceView(CouchDbStores stores) {
    stores.database("pipeline").design().sync(MANAGED_OUTPUTS);
  }

  @Override
  public List<Pipeline> findByManagingResources(Collection<ManagingResource> managingResources) {
    if (managingResources.isEmpty()) {
      return List.of();
    }
    var keys = managingResources.stream().distinct().map(o -> List.of(o.resourceType(), o.resourceId())).toList();
    return view(MANAGED_OUTPUTS.name() + "/" + BY_MANAGING_RESOURCE, Pipeline.class).keys(keys).docs().stream()
        .sorted(Comparator.comparingLong(Pipeline::getCreatedAt).thenComparing(Pipeline::getPipelineId))
        .toList();
  }

  @Override
  public List<String> getPipelinesUsingAdapter(String adapterId) {
    return new ArrayList<>(view(ADAPTER_VIEW, Pipeline.class)
        .key(adapterId)
        .values(String.class));
  }

  @Override
  public List<Pipeline> findAll() {
    List<Pipeline> pipelines = findAll(ALL_PIPELINES_VIEW);

    List<Pipeline> result = new ArrayList<>();
    for (Pipeline p : pipelines) {
      if (p.getActions() != null) {
        result.add(p);
      }
    }
    return result;
  }
}