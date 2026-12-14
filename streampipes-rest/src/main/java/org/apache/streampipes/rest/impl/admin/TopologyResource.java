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

package org.apache.streampipes.rest.impl.admin;

import org.apache.streampipes.model.topology.ImpactItem;
import org.apache.streampipes.model.topology.TopologyFindings;
import org.apache.streampipes.model.topology.TopologyGraph;
import org.apache.streampipes.resource.management.topology.TopologyDirection;
import org.apache.streampipes.resource.management.topology.TopologyQuery;
import org.apache.streampipes.resource.management.topology.TopologyService;
import org.apache.streampipes.resource.management.topology.finding.TopologyFindingService;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.rest.security.AuthConstants;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v2/admin/topology")
public class TopologyResource extends AbstractAuthGuardedRestResource {

  private final TopologyService topologyService;
  private final TopologyFindingService findingService;

  public TopologyResource(TopologyService topologyService, TopologyFindingService findingService) {
    this.topologyService = topologyService;
    this.findingService = findingService;
  }

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "Get the topology of endpoints, adapters, pipelines, datasets, charts and dashboards",
      tags = {"Topology"})
  public TopologyGraph getTopology(@RequestParam(value = "focus", required = false) String focus,
                                   @RequestParam(value = "direction", defaultValue = "both") String direction,
                                   @RequestParam(value = "depth", defaultValue = "0") int depth,
                                   @RequestParam(value = "types", required = false) String types,
                                   @RequestParam(value = "asset", required = false) String asset,
                                   @Parameter(description = "Build the graph from the stored resources instead of "
                                       + "the snapshot of up to 30 seconds")
                                   @RequestParam(value = "fresh", defaultValue = "false") boolean fresh) {
    var query = new TopologyQuery(
        blankToNull(focus),
        parseDirection(direction),
        requireNonNegative(depth),
        parseTypes(types),
        blankToNull(asset),
        TopologyQuery.DEFAULT_MAX_NODES
    );
    if (fresh) {
      topologyService.invalidate();
    }
    try {
      return topologyService.graph(query);
    } catch (NoSuchElementException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    }
  }

  @GetMapping(path = "impact", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "List everything upstream or downstream of a topology node", tags = {"Topology"})
  public List<ImpactItem> getImpact(@RequestParam("nodeId") String nodeId,
                                    @RequestParam(value = "direction", defaultValue = "down") String direction,
                                    @RequestParam(value = "depth", defaultValue = "0") int depth) {
    var parsedDirection = parseDirection(direction);
    if (parsedDirection == TopologyDirection.BOTH) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "direction must be up or down");
    }
    try {
      return topologyService.impact(nodeId, parsedDirection, requireNonNegative(depth));
    } catch (NoSuchElementException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
    }
  }

  @GetMapping(path = "findings", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "Check the topology for problems, e.g. running pipelines whose adapter is stopped",
      tags = {"Topology"})
  public TopologyFindings getFindings(@Parameter(description = "Check the stored resources instead of the "
                                          + "snapshot of up to 30 seconds")
                                      @RequestParam(value = "fresh", defaultValue = "false") boolean fresh) {
    if (fresh) {
      topologyService.invalidate();
    }
    return findingService.findings();
  }

  private static TopologyDirection parseDirection(String direction) {
    try {
      return TopologyDirection.parse(direction);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "direction must be up, down or both");
    }
  }

  private static int requireNonNegative(int depth) {
    if (depth < 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "depth must not be negative");
    }
    return depth;
  }

  private static Set<String> parseTypes(String types) {
    if (types == null || types.isBlank()) {
      return Set.of();
    }
    return Arrays.stream(types.split(","))
        .map(String::trim)
        .filter(type -> !type.isEmpty())
        .collect(Collectors.toSet());
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
