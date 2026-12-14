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
import org.apache.streampipes.resource.management.topology.TopologyStreamLink;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.ADAPTER;
import static org.apache.streampipes.resource.management.topology.CoreTopologyTypes.nodeId;

/**
 * Adapters and the data stream each of them publishes.
 */
public class AdapterTopologyContributor implements TopologyContributor {

  private final IAdapterStorage adapterStorage;

  public AdapterTopologyContributor(IAdapterStorage adapterStorage) {
    this.adapterStorage = adapterStorage;
  }

  @Override
  public List<TopologyNodeType> nodeTypes() {
    return List.of(ADAPTER);
  }

  @Override
  public TopologyContribution contribute() {
    var nodes = new ArrayList<TopologyNode>();
    var streams = new ArrayList<TopologyStreamLink>();
    for (var adapter : adapterStorage.findAll()) {
      var adapterNodeId = nodeId(ADAPTER, adapter.getElementId());
      nodes.add(new TopologyNode(
          adapterNodeId,
          ADAPTER.id(),
          adapter.getElementId(),
          adapter.getName(),
          adapter.isRunning() ? TopologyNodeStatus.RUNNING : TopologyNodeStatus.STOPPED,
          List.of(),
          Map.of("appId", String.valueOf(adapter.getAppId()))));
      if (adapter.getCorrespondingDataStreamElementId() != null) {
        streams.add(TopologyStreamLink.produces(adapter.getCorrespondingDataStreamElementId(), adapterNodeId));
      }
    }
    return new TopologyContribution(nodes, List.of(), streams);
  }
}
