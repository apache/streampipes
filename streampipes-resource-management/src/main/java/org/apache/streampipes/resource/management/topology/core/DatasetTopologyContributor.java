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

package org.apache.streampipes.resource.management.topology.core;

import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import java.util.List;
import java.util.Map;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Datasets, keyed by element ID: the dataset name can change, and pipelines and charts are bound to the ID.
 */
public class DatasetTopologyContributor implements TopologyContributor {

  private final IDatasetMetadataStorage datasetStorage;

  public DatasetTopologyContributor(IDatasetMetadataStorage datasetStorage) {
    this.datasetStorage = datasetStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(DATASET);
  }

  @Override
  public TopologyContribution contribute() {
    return TopologyContribution.nodes(datasetStorage.findAll().stream()
        .filter(dataset -> dataset.getElementId() != null)
        .map(dataset -> new TopologyNode(
            nodeId(DATASET, dataset.getElementId()),
            DATASET.id(),
            dataset.getElementId(),
            dataset.getMeasureName(),
            TopologyNodeStatus.NONE,
            List.of(),
            Map.of()))
        .toList());
  }
}
