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

package org.apache.streampipes.model.topology;

import org.apache.streampipes.model.shared.annotation.TsModel;

import java.util.List;
import java.util.Map;

/**
 * A resource or external system in the topology.
 *
 * @param id         unique node id, {@code <type>:<key>}
 * @param type       node type id
 * @param elementId  id of the underlying resource, or null for derived nodes such as endpoints
 * @param label      display name
 * @param status     runtime status
 * @param assetIds   assets the resource belongs to, including parent assets
 * @param attributes additional values, e.g. {@code appId} or {@code protocol}; the attribute {@value #CONTEXT}
 *                   names what the resource belongs to and is shown after the type instead of in the label
 */
@TsModel
public record TopologyNode(String id,
                           String type,
                           String elementId,
                           String label,
                           TopologyNodeStatus status,
                           List<String> assetIds,
                           Map<String, String> attributes) {

  /**
   * Attribute with the context of a node, e.g. the line a station's log belongs to. With it, the label only
   * needs to name what distinguishes the node from its neighbours.
   */
  public static final String CONTEXT = "context";

  public TopologyNode withAssetIds(List<String> assetIds) {
    return new TopologyNode(id, type, elementId, label, status, assetIds, attributes);
  }
}
