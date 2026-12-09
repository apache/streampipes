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
package org.apache.streampipes.rest.impl.dataset;

import org.apache.streampipes.dataexplorer.api.IDatasetMetadataManagement;
import org.apache.streampipes.dataexplorer.management.DataExplorerDispatcher;
import org.apache.streampipes.model.client.user.DefaultPrivilege;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.message.Notifications;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.resource.management.permission.SpPermissionEvaluator;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.rest.shared.exception.SpMessageException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public class AbstractDatasetResource extends AbstractAuthGuardedRestResource {

  final IDatasetMetadataManagement datasetMetadataManagement;
  private final SpResourceManager resourceManager;

  public AbstractDatasetResource(SpResourceManager resourceManager) {
    this.resourceManager = resourceManager;
    this.datasetMetadataManagement = new DataExplorerDispatcher().getSchemaManagement(resourceManager);
  }

  /**
   * required by Spring expression
   */
  public boolean hasReadAuthority() {
    return isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_READ_DATASET_VALUE);
  }

  /**
   * required by Spring expression
   */
  public boolean hasWriteAuthority() {
    return isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_WRITE_DATASET_VALUE);
  }

  protected IDatasetMetadataManagement getDatasetMetadataManagement() {
    return datasetMetadataManagement;
  }

  /**
   * Resolves the dataset a caller refers to, either by its element ID or by its current name.
   */
  protected Optional<DatasetMetadata> resolveDataset(String identifier) {
    return datasetMetadataManagement.resolve(identifier);
  }

  /**
   * required by Spring expression, do not delete if IDE shows this as unused
   * @param identifier the element ID or the current name of the dataset
   * @param permission read or write privilege
   * @return false if the dataset exists and the user has no permission. An unknown identifier passes, so that the
   * endpoint can answer "not found", for example for the former name of a renamed dataset.
   */
  public boolean hasDatasetPermission(String identifier,
                                      String permission) {
    return resolveDataset(identifier)
        .map(dataset -> hasPermission(dataset, permission))
        .orElse(true);
  }

  /**
   * Resolves the dataset like {@link #resolveDataset(String)} and answers the request with "not found" if there is
   * none.
   */
  protected DatasetMetadata requireDataset(String identifier) {
    return resolveDataset(identifier)
        .orElseThrow(() -> new SpMessageException(
            HttpStatus.NOT_FOUND, Notifications.error("Dataset %s not found".formatted(identifier))));
  }

  protected boolean hasPermission(DatasetMetadata dataset,
                                  String permission) {
    var spPermissionEvaluator = new SpPermissionEvaluator(resourceManager.managePermissions().getDb());
    var authentication = SecurityContextHolder.getContext()
        .getAuthentication();
    return spPermissionEvaluator.hasPermission(
        authentication,
        dataset.getElementId(),
        permission);
  }
}
