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

import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.TopologyNodeType;
import org.apache.streampipes.resource.management.DatasetSinks;
import org.apache.streampipes.resource.management.topology.TopologyContribution;
import org.apache.streampipes.resource.management.topology.TopologyContributor;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.DATASET;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.FEEDS;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.PIPELINE;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.WRITES;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Pipelines, the adapters feeding them (through the adapter's data stream) and the datasets they write.
 */
public class PipelineTopologyContributor implements TopologyContributor {

  private final IPipelineStorage pipelineStorage;
  private final IAdapterStorage adapterStorage;

  public PipelineTopologyContributor(IPipelineStorage pipelineStorage, IAdapterStorage adapterStorage) {
    this.pipelineStorage = pipelineStorage;
    this.adapterStorage = adapterStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(PIPELINE);
  }

  @Override
  public TopologyContribution contribute() {
    Map<String, String> adapterByStreamId = new HashMap<>();
    for (AdapterDescription adapter : adapterStorage.findAll()) {
      if (adapter.getCorrespondingDataStreamElementId() != null) {
        adapterByStreamId.put(adapter.getCorrespondingDataStreamElementId(), adapter.getElementId());
      }
    }

    var nodes = new ArrayList<TopologyNode>();
    var edges = new ArrayList<TopologyEdge>();
    for (Pipeline pipeline : pipelineStorage.findAll()) {
      var pipelineNodeId = nodeId(PIPELINE, pipeline.getElementId());
      nodes.add(new TopologyNode(pipelineNodeId, PIPELINE.id(), pipeline.getElementId(), pipeline.getName(),
          status(pipeline), List.of(), Map.of()));

      if (pipeline.getStreams() != null) {
        pipeline.getStreams().stream()
            .map(stream -> adapterByStreamId.get(stream.getElementId()))
            .filter(adapterId -> adapterId != null)
            .distinct()
            .forEach(adapterId -> edges.add(TopologyEdge.of(nodeId(ADAPTER, adapterId), pipelineNodeId, FEEDS)));
      }
      DatasetSinks.measureNames(pipeline).stream()
          .distinct()
          .forEach(measure -> edges.add(TopologyEdge.of(pipelineNodeId, nodeId(DATASET, measure), WRITES)));
    }
    return new TopologyContribution(nodes, edges);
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
