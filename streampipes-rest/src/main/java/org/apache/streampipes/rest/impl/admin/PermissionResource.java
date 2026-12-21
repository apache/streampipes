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

import org.apache.streampipes.export.GenericStorageResourceRegistry;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.pipeline.OutputProducer;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.PermissionResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/v2/admin/permissions")
public class PermissionResource extends AbstractAuthGuardedRestResource {

  private final SpResourceManager resources;
  private final PermissionResourceManager permissionResourceManager;

  public PermissionResource(SpResourceManager resourceManager) {
    this.resources = resourceManager;
    this.permissionResourceManager = resourceManager.managePermissions();
  }

  @GetMapping(path = "objects/{objectInstanceId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public List<Permission> getPermissionForObject(@PathVariable("objectInstanceId") String objectInstanceId) {
    var principalId = getAuthenticatedUserSid();
    var permission = permissionResourceManager.findForObjectId(objectInstanceId);
    if (isAdminOrOwner(principalId, permission)) {
      return permission;
    } else {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins or owners can receive permissions");
    }
  }

  @PutMapping(path = "{permissionId}", consumes = MediaType.APPLICATION_JSON_VALUE)
  public void updatePermission(@PathVariable("permissionId") String permissionId,
                               @RequestBody Permission permission,
                               @RequestParam(value = "dependentResourceIds", required = false)
                               List<String> dependentResourceIds) {
    var stored = permissionResourceManager.findForObjectId(permission.getObjectInstanceId()).stream()
        .filter(p -> permissionId.equals(p.getPermissionId())).findFirst().orElse(null);
    if (stored == null || !permissionId.equals(permission.getPermissionId())
        || !stored.getObjectInstanceId().equals(permission.getObjectInstanceId())
        || !isAdminOrOwner(getAuthenticatedUserSid(), List.of(stored))) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins or owners can update permissions");
    }

    permission.setObjectClassName(stored.getObjectClassName());
    var dependencies = dependentPipelines(stored);
    // Older clients omit the list. A client can check its snapshot, never choose the targets.
    if (dependentResourceIds != null && !new HashSet<>(dependencies).equals(new HashSet<>(dependentResourceIds))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Dependent resources changed. Refresh before editing.");
    }
    if (!Objects.equals(stored.getRev(), permission.getRev())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Permissions changed. Refresh before editing.");
    }
    permissionResourceManager.update(permission, dependencies);
  }

  private List<String> dependentPipelines(Permission stored) {
    var id = stored.getObjectInstanceId();
    var type = stored.getObjectClassName();
    if (Pipeline.class.getCanonicalName().equals(type)) {
      var pipeline = resources.managePipelines().find(id);
      if (pipeline != null && pipeline.isManaged()) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Change permissions on the managing resource");
      }
      return List.of();
    }

    OutputProducer producer;
    if (SpDataStream.class.getCanonicalName().equals(type)) {
      // Adapter permissions belong to the stream, not the adapter document.
      var stream = resources.manageDataStreams().find(id);
      if (stream == null || stream.getCorrespondingAdapterId() == null) {
        return List.of();
      }
      var adapter = resources.manageAdapters().getDb().getElementById(stream.getCorrespondingAdapterId());
      if (adapter == null || !id.equals(adapter.getCorrespondingDataStreamElementId())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Inconsistent adapter stream");
      }
      producer = adapter;
    } else {
      var registration = GenericStorageResourceRegistry.INSTANCE.outputProducerFor(type);
      if (registration.isEmpty()) {
        return List.of();
      }
      var document = registration.get().createResolver(resources.getGenericStorage()).findDocument(id);
      if (!(document instanceof OutputProducer parent) || !id.equals(parent.getElementId())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Missing managing resource");
      }
      producer = parent;
    }

    var pipelines = resources.managePipelines();
    return producer.getManagedPipelineIds().stream().distinct().filter(pipelineId -> {
      var pipeline = pipelines.find(pipelineId);
      if (pipeline == null) {
        return false;
      }
      if (!producer.managingResource().equals(pipeline.getManagedBy())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Inconsistent managed pipeline ownership");
      }
      return true;
    }).toList();
  }

  private boolean isAdminOrOwner(String principalId, List<Permission> permission) {
    if (Objects.isNull(permission) || permission.isEmpty()) {
      return false;
    }
    return isAdminOrHasAnyAuthority()
        || permission.stream().anyMatch(p -> p.getOwnerSid().equals(principalId));
  }
}
