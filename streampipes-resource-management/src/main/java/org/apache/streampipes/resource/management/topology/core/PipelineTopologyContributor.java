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

import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.DatasetSinkResolver;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.resource.management.topology.TopologyStreamLink;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.PIPELINE;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.WRITES;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Pipelines, the data streams they read and the datasets they write. Which resource produces a
 * stream, e.g. an adapter, is resolved by the topology service from the stream links. A dataset
 * sink is linked to the dataset it is bound to, otherwise to the dataset with the name it carries;
 * a sink whose dataset does not exist yet adds no edge.
 */
public class PipelineTopologyContributor implements TopologyContributor {

  private final IPipelineStorage pipelineStorage;
  private final IDatasetMetadataStorage datasetStorage;

  public PipelineTopologyContributor(IPipelineStorage pipelineStorage,
                                     IDatasetMetadataStorage datasetStorage) {
    this.pipelineStorage = pipelineStorage;
    this.datasetStorage = datasetStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(PIPELINE);
  }

  @Override
  public TopologyContribution contribute() {
    var nodes = new ArrayList<TopologyNode>();
    var edges = new ArrayList<TopologyEdge>();
    var streams = new ArrayList<TopologyStreamLink>();
    for (Pipeline pipeline : pipelineStorage.findAll()) {
      var pipelineNodeId = nodeId(PIPELINE, pipeline.getElementId());
      nodes.add(new TopologyNode(pipelineNodeId, PIPELINE.id(), pipeline.getElementId(), pipeline.getName(),
          status(pipeline), List.of(), Map.of()));

      if (pipeline.getStreams() != null) {
        pipeline.getStreams().stream()
            .map(SpDataStream::getElementId)
            .filter(Objects::nonNull)
            .distinct()
            .forEach(streamId -> streams.add(TopologyStreamLink.consumes(streamId, pipelineNodeId)));
      }
      DatasetSinkBinding.datasetSinks(pipeline).stream()
          .map(sink -> DatasetSinkResolver.resolveDataset(sink, datasetStorage))
          .flatMap(Optional::stream)
          .map(DatasetMetadata::getElementId)
          .distinct()
          .forEach(datasetId -> edges.add(TopologyEdge.of(pipelineNodeId, nodeId(DATASET, datasetId), WRITES)));
    }
    return new TopologyContribution(nodes, edges, streams);
  }

  static TopologyNodeStatus status(Pipeline pipeline) {
    if (!pipeline.isRunning()) {
      return TopologyNodeStatus.STOPPED;
    }
    var health = pipeline.getHealthStatus();
    if (health == PipelineHealthStatus.FAILURE) {
      return TopologyNodeStatus.ERROR;
    }
    if (health == PipelineHealthStatus.REQUIRES_ATTENTION || health == PipelineHealthStatus.HANDLE_MEASUREMENT_UPDATE) {
      return TopologyNodeStatus.WARNING;
    }
    return TopologyNodeStatus.RUNNING;
  }
}
