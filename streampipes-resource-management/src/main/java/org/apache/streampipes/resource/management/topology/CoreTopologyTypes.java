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

package org.apache.streampipes.resource.management.topology;

import org.apache.streampipes.model.topology.TopologyLayer;
import org.apache.streampipes.model.topology.TopologyNodeType;

import static org.apache.streampipes.model.topology.TopologyNodeType.ELEMENT_ID;

/**
 * Node types and relations of the core resources.
 */
public final class CoreTopologyTypes {

  public static final TopologyNodeType INBOUND_ENDPOINT =
      new TopologyNodeType("inbound-endpoint", "Endpoint", "lan", TopologyLayer.SOURCE, null);
  public static final TopologyNodeType ADAPTER =
      new TopologyNodeType("adapter", "Adapter", "power", TopologyLayer.INGEST, null,
          "/connect/details/" + ELEMENT_ID);
  public static final TopologyNodeType PIPELINE =
      new TopologyNodeType("pipeline", "Pipeline", "play_arrow", TopologyLayer.PROCESS, null,
          "/pipelines/details/" + ELEMENT_ID);
  public static final TopologyNodeType DATASET =
      new TopologyNodeType("dataset", "Dataset", "dataset", TopologyLayer.STORE, null,
          "/datasets/" + ELEMENT_ID);
  public static final TopologyNodeType OUTBOUND_ENDPOINT =
      new TopologyNodeType("outbound-endpoint", "Outbound endpoint", "output", TopologyLayer.STORE, null);
  public static final TopologyNodeType CHART =
      new TopologyNodeType("chart", "Chart", "query_stats", TopologyLayer.CONSUME, null,
          "/chart/" + ELEMENT_ID);
  public static final TopologyNodeType DASHBOARD =
      new TopologyNodeType("dashboard", "Dashboard", "dashboard", TopologyLayer.PRESENT, null,
          "/dashboard/" + ELEMENT_ID);

  public static final String FEEDS = "feeds";
  public static final String WRITES = "writes";
  public static final String PUBLISHES_TO = "publishesTo";
  public static final String QUERIED_BY = "queriedBy";
  public static final String SHOWN_IN = "shownIn";

  private CoreTopologyTypes() {
  }

  public static String nodeId(TopologyNodeType type, String key) {
    return type.id() + ":" + key;
  }
}
