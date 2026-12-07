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

import org.apache.streampipes.manager.endpoint.EndpointResolutionDispatcher;
import org.apache.streampipes.manager.endpoint.EndpointResolutionManager;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.rest.security.AuthConstants;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v2/admin/topology/endpoints")
public class EndpointResolutionResource extends AbstractAuthGuardedRestResource {

  private final EndpointResolutionManager endpointResolutionManager;
  private final EndpointResolutionDispatcher endpointResolutionDispatcher;

  public EndpointResolutionResource(EndpointResolutionManager endpointResolutionManager,
                                    EndpointResolutionDispatcher endpointResolutionDispatcher) {
    this.endpointResolutionManager = endpointResolutionManager;
    this.endpointResolutionDispatcher = endpointResolutionDispatcher;
  }

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "List the resolved external endpoints of all adapters and pipeline sinks",
      tags = {"Topology"})
  public List<EndpointResolutionResult> getEndpointResolutions() {
    return endpointResolutionManager.findAll();
  }

  @PostMapping(path = "refresh")
  @PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
  @Operation(summary = "Resolve the external endpoints again, for one adapter or pipeline or for all of them",
      tags = {"Topology"})
  public ResponseEntity<Void> refreshEndpointResolutions(
      @RequestParam(value = "resourceId", required = false) String resourceId) {
    if (resourceId == null || resourceId.isBlank()) {
      endpointResolutionDispatcher.reconcile(true);
    } else {
      endpointResolutionDispatcher.refresh(resourceId);
    }
    return ResponseEntity.accepted().build();
  }
}
