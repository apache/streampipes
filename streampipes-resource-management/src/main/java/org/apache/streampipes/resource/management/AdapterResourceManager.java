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

import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.connect.adapter.AdapterSummaryDto;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.model.util.Cloner;
import org.apache.streampipes.resource.management.permission.SpPermissionEvaluator;
import org.apache.streampipes.resource.management.secret.SecretProvider;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.system.ICertificateStorage;

import org.springframework.security.core.Authentication;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;

public class AdapterResourceManager extends AbstractResourceManager<IAdapterStorage> {

  private final IPipelineStorage pipelineStorage;
  private final ICertificateStorage certificateStorage;
  private final ResourceDeletionManager resourceDeletionManager;
  private final SpPermissionEvaluator permissionEvaluator;
  private final PermissionResourceManager permissionResourceManager;

  public AdapterResourceManager(IAdapterStorage adapterStorage,
                                ICertificateStorage certificateStorage,
                                PermissionResourceManager permissionResourceManager,
                                ResourceDeletionManager resourceDeletionManager) {
    this(adapterStorage, certificateStorage, permissionResourceManager, resourceDeletionManager, null);
  }

  public AdapterResourceManager(IAdapterStorage adapterStorage, ICertificateStorage certificateStorage,
                                PermissionResourceManager permissionResourceManager,
                                ResourceDeletionManager resourceDeletionManager, IPipelineStorage pipelineStorage) {
    super(adapterStorage);
    this.pipelineStorage = pipelineStorage;
    this.certificateStorage = certificateStorage;
    this.resourceDeletionManager = resourceDeletionManager;
    this.permissionResourceManager = permissionResourceManager;
    this.permissionEvaluator = new SpPermissionEvaluator(permissionResourceManager.getDb());
  }

  public ResourceSummaryDto<AdapterSummaryDto> getSummary(Authentication auth) {
    var adapters = db.findAll().stream()
        .filter(adapter -> canReadAdapter(auth, adapter))
        .map(adapter -> new AdapterSummaryDto(
            adapter.getElementId(),
            adapter.getCorrespondingDataStreamElementId(),
            adapter.getName(),
            adapter.getDescription(),
            adapter.isRunning(),
            Pipeline.outputHealth(adapter.getPersistPipelineIds().stream()
                .map(id -> PipelineResourceManager.ownedOutput(adapter, pipelineStorage.getElementById(id)).orElse(null))
                .toList(), adapter.isRunning()),
            adapter.getCreatedAt(),
            adapter.getAppId(),
            adapter.getIncludedAssets(),
            adapter.getIcon()
        ))
        .toList();

    return new ResourceSummaryDto<>(adapters, adapters.size());
  }

  public List<String> getReadableAdapterIds(Authentication auth, Collection<String> elementIds) {
    if (elementIds.isEmpty()) {
      return List.of();
    }
    var requestedIds = new HashSet<>(elementIds);
    return db.findAll().stream()
        .filter(adapter -> adapter != null && requestedIds.contains(adapter.getElementId()))
        .filter(adapter -> canReadAdapter(auth, adapter))
        .map(AdapterDescription::getElementId)
        .toList();
  }

  /**
   * Takes an {@link AdapterDescription}, encrypts the password properties and stores it to the database
   *
   * @param adapterDescription input adapter description
   * @return the id of the created adapter
   */
  public String encryptAndCreate(AdapterDescription adapterDescription) throws AdapterException {
    var encryptedAdapterDescription = cloneAndEncrypt(adapterDescription);
    encryptedAdapterDescription.setRev(null);

    try {
      return db.persist(encryptedAdapterDescription).v;
    } catch (StorageConflictException e) {
      throw new AdapterException("Conflict occurred while creating the adapter", e);
    }
  }

  /**
   * Takes an {@link AdapterDescription}, encrypts the password properties and updates the corresponding database entry
   *
   * @param adapterDescription input adapter description
   */
  public void encryptAndUpdate(AdapterDescription adapterDescription) throws AdapterException {
    try {
      db.updateElement(cloneAndEncrypt(adapterDescription));
    } catch (StorageConflictException e) {
      throw new AdapterException(
          "Conflict occurred while editing the adapter with id: %s".formatted(adapterDescription.getElementId()),
          e
      );
    }
  }

  public void delete(String elementId) {
    // Remove references from certificates
    certificateStorage
        .findAll()
            .stream().filter(c -> c.getAssociatedResourceIds().contains(elementId))
            .forEach(c -> {
              c.getAssociatedResourceIds().remove(elementId);
              certificateStorage.updateElement(c);
            });

    // Then delete the adapter
    resourceDeletionManager.delete(db, elementId);
    permissionResourceManager.deleteResourceFavorites(AdapterDescription.class, elementId);
  }

  /**
   * Takes an adapterDescription and returns an encrypted copy
   */
  private AdapterDescription cloneAndEncrypt(AdapterDescription adapterDescription) {
    AdapterDescription encryptedAdapterDescription = new Cloner().adapterDescription(adapterDescription);
    SecretProvider.getEncryptionService()
                  .apply(encryptedAdapterDescription);
    return encryptedAdapterDescription;
  }

  private boolean canReadAdapter(Authentication auth, AdapterDescription adapter) {
    return adapter != null
        && adapter.getCorrespondingDataStreamElementId() != null
        && permissionEvaluator.hasPermission(auth, adapter.getCorrespondingDataStreamElementId(), "READ");
  }

}
