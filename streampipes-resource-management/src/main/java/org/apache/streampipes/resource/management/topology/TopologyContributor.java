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

import org.apache.streampipes.model.topology.TopologyNodeType;

import java.util.List;

/**
 * Adds node types, nodes and edges to the topology.
 *
 * <p>Register implementations as Spring beans; all beans of this type are collected. Core resources
 * are contributed the same way. Node ids are {@code <type>:<key>}; edges may point to nodes of other
 * contributors, and edges to unknown nodes are dropped.</p>
 *
 * <p>A resource that publishes or reads a data stream declares it as a {@link TopologyStreamLink}
 * instead of drawing the edge itself; the service connects producers and consumers of the same
 * stream, whichever contributor they come from.</p>
 */
public interface TopologyContributor {

  List<TopologyNodeType> nodeTypes();

  TopologyContribution contribute();
}
