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

import java.util.Set;

/**
 * @param focusNodeId node to trace from, or null for the whole landscape
 * @param direction   trace direction when a focus is given
 * @param depth       maximum number of hops from the focus, 0 for unlimited
 * @param types       node types to keep, empty for all
 * @param assetId     asset to filter by (including child assets), or null
 * @param maxNodes    maximum number of nodes in the result
 */
public record TopologyQuery(String focusNodeId,
                            TopologyDirection direction,
                            int depth,
                            Set<String> types,
                            String assetId,
                            int maxNodes) {

  public static final int DEFAULT_MAX_NODES = 2000;

  public static TopologyQuery all() {
    return new TopologyQuery(null, TopologyDirection.BOTH, 0, Set.of(), null, DEFAULT_MAX_NODES);
  }
}
