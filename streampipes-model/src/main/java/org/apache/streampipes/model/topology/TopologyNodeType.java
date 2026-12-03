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

/**
 * A kind of node in the topology.
 *
 * @param id            stable type id, also the prefix of node ids (e.g. {@code adapter})
 * @param label         default English name
 * @param icon          Material icon name
 * @param layer         column the type belongs to
 * @param contributedBy null for core types, otherwise the name of the contributing project
 * @param detailRoute   UI route of a node's detail page with the placeholder {@value #ELEMENT_ID}, e.g.
 *                      {@code /pipelines/details/{elementId}}, optionally with a query string such as
 *                      {@code ?tab=machine-state}; null if the type has no detail page
 */
@TsModel
public record TopologyNodeType(String id,
                               String label,
                               String icon,
                               TopologyLayer layer,
                               String contributedBy,
                               String detailRoute) {

  public static final String ELEMENT_ID = "{elementId}";

  public TopologyNodeType(String id, String label, String icon, TopologyLayer layer, String contributedBy) {
    this(id, label, icon, layer, contributedBy, null);
  }
}
