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

package org.apache.streampipes.export.generator;

import org.apache.streampipes.commons.exceptions.ElementNotFoundException;
import org.apache.streampipes.export.resolver.AbstractResolver;
import org.apache.streampipes.export.resolver.AdapterResolver;
import org.apache.streampipes.export.resolver.ChartResolver;
import org.apache.streampipes.export.resolver.DashboardResolver;
import org.apache.streampipes.export.resolver.DataSourceResolver;
import org.apache.streampipes.export.resolver.FileResolver;
import org.apache.streampipes.export.resolver.GenericStorageResolverProvider;
import org.apache.streampipes.export.resolver.MeasurementResolver;
import org.apache.streampipes.export.resolver.PipelineResolver;
import org.apache.streampipes.export.utils.ArchiveEntryNames;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.file.FileManager;
import org.apache.streampipes.manager.pipeline.PersistPipelineManagement;
import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.model.export.AssetExportConfiguration;
import org.apache.streampipes.model.export.ExportConfiguration;
import org.apache.streampipes.model.export.ExportItem;
import org.apache.streampipes.model.export.StreamPipesApplicationPackage;
import org.apache.streampipes.model.pipeline.PersistPipelineOwner;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.exceptions.StorageException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class ExportPackageGenerator {

  private static final Logger LOG = LoggerFactory.getLogger(ExportPackageGenerator.class);

  private final ExportConfiguration exportConfiguration;
  private final ExtensionServiceRequestManager extensionServiceRequestManager;
  private final ObjectMapper defaultMapper;
  private final PipelineManager pipelineManager;
  private final SpResourceManager resourceManager;
  private final GenericStorageResolverProvider genericStorageResolvers;

  public ExportPackageGenerator(ExportConfiguration exportConfiguration,
                                ExtensionServiceRequestManager extensionServiceRequestManager,
                                SpResourceManager resourceManager,
                                PipelineManager pipelineManager) {
    this.exportConfiguration = exportConfiguration;
    this.extensionServiceRequestManager = extensionServiceRequestManager;
    this.pipelineManager = pipelineManager;
    this.resourceManager = resourceManager;
    this.genericStorageResolvers = new GenericStorageResolverProvider(resourceManager.getGenericStorage());
    this.defaultMapper = JacksonSerializer.getObjectMapper(Map.of(
      DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true,
      SerializationFeature.INDENT_OUTPUT, false 
    ));
  }

  public byte[] generateExportPackage() throws IOException {
    ZipFileBuilder builder = ZipFileBuilder.create();
    var manifest = new StreamPipesApplicationPackage();
    Set<String> exportedGenericStorageDocumentIds = new HashSet<>();

    addAssets(builder, exportConfiguration
        .getAssetExportConfiguration()
        .stream()
        .map(AssetExportConfiguration::getAssetId)
        .collect(Collectors.toList()), manifest);

    var dashboardResourceManager = resourceManager.manageDashboards();
    var pipelineResourceManager = resourceManager.managePipelines();
    var datasetResourceManager = resourceManager.manageDataLakeMeasures();
    var fileMetadataStorage = resourceManager.getFileMetadataStorage();

    this.exportConfiguration.getAssetExportConfiguration().forEach(config -> {
      config.getAdapters().forEach(item -> addDoc(builder,
          item,
          new AdapterResolver(extensionServiceRequestManager, resourceManager),
          manifest::addAdapter));

      config.getDataSources().forEach(item -> addDoc(builder,
          item,
          new DataSourceResolver(resourceManager.manageDataStreams().getDb()),
          manifest::addDataSource));

      config.getDataLakeMeasures().forEach(item -> addDoc(builder,
          item,
          new MeasurementResolver(datasetResourceManager.getDb()),
          manifest::addDatasetMetadata));

      config.getPipelines().forEach(item -> addDoc(builder,
          item,
          new PipelineResolver(extensionServiceRequestManager, pipelineManager, pipelineResourceManager),
          manifest::addPipeline));

      config.getDashboards().forEach(item -> {
        var resolver = new DashboardResolver(dashboardResourceManager);
        addDoc(builder,
            item,
            new DashboardResolver(dashboardResourceManager),
            manifest::addDashboard);
        var charts = resolver.getCharts(item.getResourceId());
        var chartResolver = new ChartResolver(resourceManager);
        charts.forEach(widgetId -> addDoc(builder, widgetId, chartResolver, manifest::addDataView));
      });

      config.getDataViews().forEach(item -> {
        addDoc(builder,
            item,
            new ChartResolver(resourceManager),
            manifest::addDataView);
      });

      config.getGenericStorageDocuments().forEach(item -> {
        addGenericStorageDocument(builder,
            item,
            manifest::addGenericStorageDocument,
            exportedGenericStorageDocumentIds);
      });

      config.getLabels().forEach(item -> {
        addGenericStorageDocument(builder, item, manifest::addGenericStorageDocument, exportedGenericStorageDocumentIds);
      });

      config.getSites().forEach(item -> {
        addGenericStorageDocument(builder, item, manifest::addGenericStorageDocument, exportedGenericStorageDocumentIds);
      });

      config.getFiles().forEach(item -> {
        if (item.isSelected()) {
          var fileResolver = new FileResolver(fileMetadataStorage);
          String filename = fileResolver.findDocument(item.getResourceId()).getFilename();
          addDoc(builder, item, new FileResolver(fileMetadataStorage), manifest::addFile);
          try {
            builder.addBinary(filename, Files.readAllBytes(
                new FileManager(
                    resourceManager.getCoreConfigurationStorage(),
                    resourceManager.getFileMetadataStorage()
                ).getFile(filename).toPath())
            );
          } catch (IOException e) {
            LOG.warn("Could not add binary file to export package: {}", e.getMessage());
          }
        }
      });
    });

    if (exportConfiguration.getGenericStorageDocuments() != null) {
      exportConfiguration.getGenericStorageDocuments().forEach(item -> addGenericStorageDocument(builder,
          item,
          manifest::addGenericStorageDocument,
          exportedGenericStorageDocumentIds));
    }

    if (exportConfiguration.getGenericStorageAppDocTypes() != null) {
      exportConfiguration.getGenericStorageAppDocTypes().forEach(item -> {
        if (item.isSelected()) {
          addGenericStorageDocumentsByType(builder,
              item.getResourceId(),
              manifest::addGenericStorageDocument,
              exportedGenericStorageDocumentIds);
        }
      });
    }

    // Include each selected producer's outputs using the same archive format and importer as other pipelines.
    var outputs = new PersistPipelineManagement(resourceManager, extensionServiceRequestManager);
    var pipelineResolver = new PipelineResolver(extensionServiceRequestManager, pipelineManager, pipelineResourceManager);
    Consumer<PersistPipelineOwner> addOutputs = owner -> outputs.resolve(owner.getPersistPipelineIds(), owner.outputStreamId())
        .forEach(p -> addDoc(builder, p.getPipelineId(), pipelineResolver, manifest::addPipeline));
    exportConfiguration.getAssetExportConfiguration().stream().flatMap(config -> config.getAdapters().stream())
        .filter(ExportItem::isSelected).map(item -> resourceManager.manageAdapters().getDb().getElementById(item.getResourceId()))
        .filter(java.util.Objects::nonNull).forEach(addOutputs);
    for (var id : exportedGenericStorageDocumentIds) {
      var document = resourceManager.getGenericStorage().findOneWithNullIfEmpty(id);
      if (document != null) {
        genericStorageResolvers.registrationFor(document)
            .map(entry -> entry.permissions().resourceClass())
            .filter(PersistPipelineOwner.class::isAssignableFrom)
            .map(type -> (PersistPipelineOwner) JacksonSerializer.getObjectMapper().convertValue(document, type))
            .ifPresent(addOutputs);
      }
    }

    builder.addManifest(defaultMapper.writeValueAsString(manifest));


    return builder.buildZip();
  }

  private void addDoc(ZipFileBuilder builder,
                      String resourceId,
                      AbstractResolver<?> resolver,
                      Consumer<String> function) {
    addDoc(builder, new ExportItem(resourceId, "", true), resolver, function);
  }

  private void addDoc(ZipFileBuilder builder,
                      ExportItem exportItem,
                      AbstractResolver<?> resolver,
                      Consumer<String> function) {
    addDoc(builder, exportItem, resolver::getSerializedDocument, function);
  }

  private void addDoc(ZipFileBuilder builder,
                      ExportItem exportItem,
                      DocumentExporter exporter,
                      Consumer<String> function) {
    try {
      if (exportItem.isSelected()) {
        var resourceId = exportItem.getResourceId();
        var sanitizedResourceId = ArchiveEntryNames.forResourceId(resourceId);
        builder.addText(sanitizedResourceId, exporter.serialize(resourceId));
        function.accept(sanitizedResourceId);
      }
    } catch (JsonProcessingException | ElementNotFoundException e) {
      LOG.warn("Could not export document with resource id {}", exportItem.getResourceId(), e);
    }
  }

  @FunctionalInterface
  private interface DocumentExporter {
    String serialize(String resourceId) throws JsonProcessingException, ElementNotFoundException;
  }

  private void addGenericStorageDocumentsByType(ZipFileBuilder builder,
                                                String appDocType,
                                                Consumer<String> function,
                                                Set<String> exportedGenericStorageDocumentIds) {
    try {
      resourceManager.getGenericStorage()
          .findAll(appDocType)
          .forEach(document -> addGenericStorageDocument(builder,
              new ExportItem(document.get("_id").toString(), "", true),
              function,
              exportedGenericStorageDocumentIds));
    } catch (StorageException e) {
      LOG.warn("Could not load generic storage documents for appDocType {}", appDocType, e);
    }
  }

  private void addGenericStorageDocument(ZipFileBuilder builder,
                                         ExportItem exportItem,
                                         Consumer<String> function,
                                         Set<String> exportedGenericStorageDocumentIds) {
    if (exportItem.isSelected() && exportedGenericStorageDocumentIds.add(exportItem.getResourceId())) {
      addDoc(builder, exportItem, genericStorageResolvers::getSerializedDocument, function);
    }
  }

  private void addAssets(ZipFileBuilder builder,
                         List<String> assetIds,
                         StreamPipesApplicationPackage manifest) {
    assetIds.forEach(assetId -> {
      try {
        var asset = getAsset(assetId);
        asset.remove("_rev");
        builder.addText(String.valueOf(asset.get("_id")), this.defaultMapper.writeValueAsString(asset));
        manifest.addAsset(String.valueOf(asset.get("_id")));
      } catch (IOException | StorageException e) {
        LOG.warn("Could not add asset to export package: {}", e.getMessage());
      }
    });
  }

  private Map<String, Object> getAsset(String assetId) {
    return resourceManager.getGenericStorage().findOne(assetId);
  }
}
