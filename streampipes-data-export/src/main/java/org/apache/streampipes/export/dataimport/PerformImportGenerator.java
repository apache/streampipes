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

package org.apache.streampipes.export.dataimport;

import org.apache.streampipes.export.GenericStorageResourceRegistry;
import org.apache.streampipes.export.model.PermissionInfo;
import org.apache.streampipes.export.resolver.AbstractResolver;
import org.apache.streampipes.export.resolver.AdapterResolver;
import org.apache.streampipes.export.resolver.ChartResolver;
import org.apache.streampipes.export.resolver.DashboardResolver;
import org.apache.streampipes.export.resolver.DataSourceResolver;
import org.apache.streampipes.export.resolver.FileResolver;
import org.apache.streampipes.export.resolver.GenericStorageDocumentResolver;
import org.apache.streampipes.export.resolver.GenericStorageResolverProvider;
import org.apache.streampipes.export.resolver.MeasurementResolver;
import org.apache.streampipes.export.resolver.PipelineResolver;
import org.apache.streampipes.export.utils.ArchiveEntryNames;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.file.FileHandler;
import org.apache.streampipes.manager.permission.PermissionManager;
import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.assets.SpAssetModel;
import org.apache.streampipes.model.dashboard.DashboardModel;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.export.AssetExportConfiguration;
import org.apache.streampipes.model.export.ExportItem;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageNotFoundException;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.system.IGenericStorage;

import com.fasterxml.jackson.core.JsonProcessingException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PerformImportGenerator extends ImportGenerator<Void> {

  private final GenericStorageResolverProvider genericStorageResolvers;
  private final AssetExportConfiguration config;
  private final IGenericStorage genericStorage;
  private final List<Pipeline> managedPipelines = new ArrayList<>();
  private final Set<PermissionInfo> permissionsToStore = new HashSet<>();
  private final String ownerSid;
  private final ExtensionServiceRequestManager extensionServiceRequestManager;
  private final PipelineManager pipelineManager;
  private final SpResourceManager resourceManager;
  private final IDatasetMetadataStorage datasetStorage;

  public PerformImportGenerator(AssetExportConfiguration config,
                                String ownerSid,
                                ExtensionServiceRequestManager extensionServiceRequestManager,
                                SpResourceManager resourceManager,
                                PipelineManager pipelineManager) {
    this(config, ownerSid, extensionServiceRequestManager, resourceManager, pipelineManager,
        GenericStorageResourceRegistry.INSTANCE);
  }

  public PerformImportGenerator(AssetExportConfiguration config,
                                String ownerSid,
                                ExtensionServiceRequestManager extensionServiceRequestManager,
                                SpResourceManager resourceManager,
                                PipelineManager pipelineManager,
                                GenericStorageResourceRegistry resourceRegistry) {
    this.config = config;
    this.genericStorage = resourceManager.getGenericStorage();
    this.genericStorageResolvers = new GenericStorageResolverProvider(genericStorage, resourceRegistry);
    this.ownerSid = ownerSid;
    this.extensionServiceRequestManager = extensionServiceRequestManager;
    this.resourceManager = resourceManager;
    this.pipelineManager = pipelineManager;
    this.datasetStorage = resourceManager.manageDataLakeMeasures().getDb();
  }

  @Override
  protected void handleAsset(Map<String, byte[]> previewFiles, String assetId) throws IOException {
    var document = asString(previewFiles.get(assetId));
    try {
      var existing = genericStorage.findOne(assetId);
      if (config.isOverwriteExistingDocuments()) {
        genericStorage.delete(assetId, existing.get("_rev").toString());
      }
    } catch (StorageNotFoundException e) {
      // Document not found, do nothing
    }
    genericStorage.create(document);
    permissionsToStore.add(new PermissionInfo(assetId, SpAssetModel.class));
  }

  @Override
  protected void handleAdapter(String document, String adapterId) throws JsonProcessingException {
    if (shouldStore(adapterId, config.getAdapters())) {
      writeDocument(document, new AdapterResolver(extensionServiceRequestManager, resourceManager));
      // adapters do not have permissions associated
    }
  }

  @Override
  protected void handleChart(String document, String chartId) throws JsonProcessingException {
    if (shouldStore(chartId, config.getDataViews())) {
      var chartResolver = new ChartResolver(resourceManager);
      writeDocument(document, chartResolver);
      var chart = chartResolver.deserializeDocument(document);
      permissionsToStore.add(new PermissionInfo(chart.getElementId(), DataExplorerWidgetModel.class));
    }
  }

  @Override
  protected void handleDashboard(String document, String dashboardId) throws JsonProcessingException {
    if (shouldStore(dashboardId, config.getDashboards())) {
      var dashboardResourceManager = resourceManager.manageDashboards();
      writeDocument(document, new DashboardResolver(dashboardResourceManager));
      var dashboard = new DashboardResolver(dashboardResourceManager).deserializeDocument(document);
      permissionsToStore.add(new PermissionInfo(dashboard.getElementId(), DashboardModel.class));
    }
  }

  @Override
  protected void handleDataSource(String document, String dataSourceId) throws JsonProcessingException {
    if (shouldStore(dataSourceId, config.getDataSources())) {
      writeDocument(document, new DataSourceResolver(resourceManager.manageDataStreams().getDb()));
      var dataStream = new DataSourceResolver(resourceManager.manageDataStreams().getDb()).deserializeDocument(document);
      permissionsToStore.add(new PermissionInfo(dataStream.getElementId(), SpDataStream.class));
    }
  }

  @Override
  protected void handlePipeline(String document, String pipelineId) throws JsonProcessingException {
    if (shouldStore(pipelineId, config.getPipelines())) {
      var resolver = new PipelineResolver(extensionServiceRequestManager, pipelineManager, resourceManager.managePipelines());
      writeDocument(document, resolver);
      var pipeline = resolver.deserializeDocument(document);
      if (pipeline.isManaged()) {
        managedPipelines.add(pipeline);
      } else {
        permissionsToStore.add(new PermissionInfo(pipeline.getPipelineId(), Pipeline.class));
      }
    }
  }

  @Override
  protected void handleDatasetMetadata(String document, String datasetMetadataId) throws JsonProcessingException {
    if (shouldStore(datasetMetadataId, config.getDataLakeMeasures())) {
      writeDocument(document, new MeasurementResolver(datasetStorage));
      permissionsToStore.add(new PermissionInfo(datasetMetadataId, DatasetMetadata.class));
    }
  }

  @Override
  protected void handleFile(String document,
                            String fileMetadataId,
                            Map<String, byte[]> zipContent) throws IOException {
    var resolver = new FileResolver(resourceManager.getFileMetadataStorage());
    var fileMetadata = resolver.readDocument(document);
    writeDocument(document, resolver);
    byte[] file = zipContent.get(
        fileMetadata.getFilename().substring(0, fileMetadata.getFilename().lastIndexOf(".")));
    new FileHandler(resourceManager.getCoreConfigurationStorage())
        .storeFile(fileMetadata.getFilename(), new ByteArrayInputStream(file));
  }

  @Override
  protected void handleLabel(String document, String labelId) throws JsonProcessingException {
    if (shouldStore(labelId, config.getLabels())) {
      writeDocument(document, new GenericStorageDocumentResolver(genericStorage));
    }
  }

  @Override
  protected void handleSite(String document, String siteId) throws JsonProcessingException {
    if (shouldStore(siteId, config.getSites())) {
      writeDocument(document, new GenericStorageDocumentResolver(genericStorage));
    }
  }

  @Override
  protected void handleGenericStorageDocument(String document, String documentId) throws JsonProcessingException {
    if (shouldStore(documentId, config.getGenericStorageDocuments())) {
      var resolver = new GenericStorageDocumentResolver(genericStorage);
      var storedDocument = resolver.readDocument(document);
      if (!(storedDocument.get("_id") instanceof String resourceId)
          || !(documentId.equals(resourceId) || documentId.equals(ArchiveEntryNames.forResourceId(resourceId)))) {
        throw new IllegalArgumentException("Generic document id does not match manifest: " + documentId);
      }
      writeDocument(document, genericStorageResolvers.resolverFor(storedDocument));
      genericStorageResolvers.registrationFor(storedDocument).ifPresent(registration -> {
        var permissions = registration.permissions();
        if (resourceManager.managePermissions().findForObjectId(resourceId).isEmpty()) {
          resourceManager.managePermissions().createDefault(resourceId,
              permissions.resourceClass(), ownerSid, permissions.publicElement());
        }
      });
    }
  }

  private void writeDocument(String document,
                             AbstractResolver<?> resolver) throws JsonProcessingException {
    if (config.isOverwriteExistingDocuments()) {
      resolver.deleteDocument(document, resourceManager.getResourceDeletionManager());
    }
    resolver.writeDocument(document, config);
  }

  @Override
  protected Void getReturnObject() {
    return null;
  }

  @Override
  protected void afterResourcesCreated() {
    this.permissionsToStore
        .forEach(info -> resourceManager.managePermissions().createDefault(
            info.getInstanceId(),
            info.getInstanceClass(),
            this.ownerSid,
            true));
    for (var pipeline : managedPipelines) {
      var permissions = resourceManager.managePermissions();
      permissions.create(new PermissionManager().makePermission(pipeline, ownerSid, permissions));
    }
  }

  private boolean shouldStore(String documentId,
                              Set<ExportItem> exportItems) {
    return exportItems
        .stream()
        .filter(item -> item.getResourceId().equals(documentId))
        .allMatch(ExportItem::isSelected);
  }
}
