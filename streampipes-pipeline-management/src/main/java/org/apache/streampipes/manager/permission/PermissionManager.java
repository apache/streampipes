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
package org.apache.streampipes.manager.permission;

import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.client.user.PermissionBuilder;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.PermissionResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;

public class PermissionManager {

  public Permission makePermission(Pipeline pipeline, String ownerSid, PermissionResourceManager permissions) {
    var permission = PermissionBuilder.create(pipeline.getPipelineId(), Pipeline.class, ownerSid).build();
    if (pipeline.isManaged()) {
      var parent = pipeline.getManagedBy();
      var adapter = "adapter".equals(parent.resourceType());
      var permissionId = adapter ? pipeline.getStreams().getFirst().getElementId() : parent.resourceId();
      var parents = permissions.findForObjectId(permissionId);
      // A new adapter installs its stream after its sinks. Both start private with the same owner.
      if (parents.isEmpty() && adapter) {
        return permission;
      }
      if (parents.size() != 1) {
        throw new StorageConflictException("Expected one managing permission for " + permissionId);
      }
      permission.inheritAccess(parents.getFirst());
    }
    return permission;
  }
}
