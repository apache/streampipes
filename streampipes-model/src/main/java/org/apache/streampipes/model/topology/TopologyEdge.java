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
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;

import java.util.List;

/**
 * A relation in the direction of the data flow, e.g. endpoint → adapter → pipeline → dataset.
 *
 * @param source     node id the data comes from
 * @param target     node id the data goes to
 * @param relation   relation id, e.g. {@code feeds} or {@code writes}
 * @param attributes endpoint attributes for edges from or to endpoints (topic, authentication, ...)
 */
@TsModel
public record TopologyEdge(String source,
                           String target,
                           String relation,
                           List<EndpointAttribute> attributes) {

  public static TopologyEdge of(String source, String target, String relation) {
    return new TopologyEdge(source, target, relation, List.of());
  }
}
