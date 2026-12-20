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

/**
 * States that a node publishes or reads a data stream, identified by the stream's element id.
 *
 * <p>The topology service turns these into {@code feeds} edges from every producer of a stream to
 * every consumer of it, so contributors do not need to know which resource produces a stream they
 * read. A consumed stream without a producer adds no edge.</p>
 *
 * @param streamId the element id of the data stream
 * @param nodeId   the id of the producing or consuming node
 * @param role     whether the node produces or consumes the stream
 */
public record TopologyStreamLink(String streamId, String nodeId, Role role) {

  public enum Role {
    PRODUCES,
    CONSUMES
  }

  public static TopologyStreamLink produces(String streamId, String nodeId) {
    return new TopologyStreamLink(streamId, nodeId, Role.PRODUCES);
  }

  public static TopologyStreamLink consumes(String streamId, String nodeId) {
    return new TopologyStreamLink(streamId, nodeId, Role.CONSUMES);
  }
}
