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
package org.apache.streampipes.resource.management;

import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.client.user.PermissionBuilder;
import org.apache.streampipes.model.dashboard.DashboardModel;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.user.IPermissionStorage;

import java.util.ArrayList;
import java.util.List;

public class PermissionResourceManager extends AbstractResourceManager<IPermissionStorage> {

  private final FavoriteCleanupManager favoriteCleanup;

  private final List<String> readAnonymousAllowedClasses = List.of(
      DashboardModel.class.getCanonicalName()
  );

  public PermissionResourceManager(IPermissionStorage permissionStorage) {
    this(permissionStorage, null);
  }

  public PermissionResourceManager(IPermissionStorage permissionStorage, FavoriteCleanupManager favoriteCleanup) {
    super(permissionStorage);
    this.favoriteCleanup = favoriteCleanup;
  }

  public List<Permission> findAll() {
    return db.findAll();
  }

  public Permission find(String elementId) {
    return db.getElementById(elementId);
  }

  public List<Permission> findForObjectId(String objectInstanceId) {
    return db.getUserPermissionsForObject(objectInstanceId);
  }

  public void create(Permission permission) {
    db.persist(permission);
  }

  public void createDefault(String objectInstanceId,
                            Class<?> objectInstanceClass,
                            String ownerSid,
                            boolean publicElement) {
    Permission permission = PermissionBuilder
        .create(objectInstanceId, objectInstanceClass, ownerSid)
        .publicElement(publicElement)
        .build();

    create(permission);
  }

  public void update(Permission permission) {
    update(permission, List.of());
  }

  public void update(Permission permission, List<String> dependentResourceIds) {
    if (!readAnonymousAllowedClasses.contains(permission.getObjectClassName())) {
      permission.setReadAnonymous(false);
    }
    var dependents = dependentResourceIds.stream().map(id -> {
      var permissions = findForObjectId(id);
      if (permissions.size() != 1
          || !Pipeline.class.getCanonicalName().equals(permissions.getFirst().getObjectClassName())) {
        throw new StorageConflictException("Expected one pipeline permission for " + id);
      }
      return permissions.getFirst();
    }).toList();

    // CouchDB updates individual documents. Keep the prior grants until the parent write succeeds.
    var rollback = new ArrayList<Permission>();
    try {
      for (var dependent : dependents) {
        var updated = PermissionBuilder.create(dependent.getObjectInstanceId(), Pipeline.class,
            permission.getOwnerSid()).build();
        updated.setPermissionId(dependent.getPermissionId());
        updated.setRev(dependent.getRev());
        updated.inheritAccess(permission);
        var saved = db.updateElement(updated);
        dependent.setRev(saved.getRev());
        rollback.add(dependent);
      }
      db.updateElement(permission);
    } catch (RuntimeException failure) {
      for (var original : rollback.reversed()) {
        try {
          db.updateElement(original);
        } catch (RuntimeException restoreFailure) {
          failure.addSuppressed(restoreFailure);
        }
      }
      throw failure;
    }
    if (favoriteCleanup != null) {
      favoriteCleanup.permissionsChanged();
    }
  }

  public void delete(Permission permission) {
    db.deleteElementById(permission.getPermissionId());
    if (favoriteCleanup != null) {
      favoriteCleanup.permissionsChanged();
    }
  }

  public void deleteResourceFavorites(Class<?> resourceClass, String resourceId) {
    if (favoriteCleanup != null) {
      favoriteCleanup.resourceDeleted(resourceClass, resourceId);
    }
  }
}
