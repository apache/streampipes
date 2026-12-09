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

import org.apache.streampipes.commons.zip.ZipFileExtractor;
import org.apache.streampipes.export.constants.ExportConstants;
import org.apache.streampipes.model.export.StreamPipesApplicationPackage;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.exceptions.StorageException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public abstract class ImportGenerator<T> {

  private static final Logger LOG = LoggerFactory.getLogger(ImportGenerator.class);
  private static final String LABELS_APP_DOC_TYPE = "sp-labels";
  private static final String SITES_APP_DOC_TYPE = "asset-sites";
  private static final String APP_DOC_TYPE_FIELD = "appDocType";

  protected ObjectMapper defaultMapper;

  public ImportGenerator() {
    this.defaultMapper = JacksonSerializer.getObjectMapper(Map.of(
      DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false,
      SerializationFeature.INDENT_OUTPUT, false 
    ));
  }

  public T generate(InputStream inputStream) throws IOException {
    Map<String, byte[]> previewFiles = new ZipFileExtractor(inputStream).extractZipToMap();

    var manifest = getManifest(previewFiles);

    for (String assetId : manifest.getAssets()) {
      try {
        handleAsset(previewFiles, assetId);
      } catch (StorageException | IOException e) {
        LOG.warn("Skipping import of asset model {} (already present with the same id)", assetId);
      }
    }

    for (String adapterId : manifest.getAdapters()) {
      try {
        handleAdapter(asString(previewFiles.get(adapterId)), adapterId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of adapter {} (already present with the same id)", adapterId);
      }
    }

    for (String chartId : manifest.getDataViews()) {
      try {
        handleChart(asString(previewFiles.get(chartId)), chartId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of chart {} (already present with the same id)", chartId);
      }
    }

    for (String dataSourceId : manifest.getDataSources()) {
      try {
        handleDataSource(asString(previewFiles.get(dataSourceId)), dataSourceId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of data source {} (already present with the same id)", dataSourceId);
      }
    }

    for (String pipelineId : manifest.getPipelines()) {
      try {
        handlePipeline(asString(previewFiles.get(pipelineId)), pipelineId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of pipeline {} (already present with the same id)", pipelineId);
      }
    }

    for (String measurementId : manifest.getDataLakeMeasures()) {
      try {
        handleDatasetMetadata(asString(previewFiles.get(measurementId)), measurementId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of data lake measure {} (already present with the same id or name)", measurementId);
      }
    }

    for (String dashboardId : manifest.getDashboards()) {
      try {
        handleDashboard(asString(previewFiles.get(dashboardId)), dashboardId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of dashboard {} (already present with the same id)", dashboardId);
      }
    }

    for (String fileMetadataId : manifest.getFiles()) {
      try {
        handleFile(asString(previewFiles.get(fileMetadataId)), fileMetadataId, previewFiles);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of file {} (already present with the same id)", fileMetadataId);
      }
    }

    for (String documentId : manifest.getGenericStorageDocuments()) {
      try {
        handleGenericStorageDocumentByType(asString(previewFiles.get(documentId)), documentId);
      } catch (StorageConflictException e) {
        LOG.warn("Skipping import of generic storage doc {} (already present with the same id)", documentId);
      }
    }

    afterResourcesCreated();

    return getReturnObject();
  }

  protected String asString(byte[] bytes) {
    return new String(bytes, StandardCharsets.UTF_8);
  }

  private StreamPipesApplicationPackage getManifest(Map<String, byte[]> previewFiles) throws JsonProcessingException {
    return this.defaultMapper.readValue(asString(previewFiles.get(ExportConstants.MANIFEST)),
        StreamPipesApplicationPackage.class);
  }

  protected abstract void handleAsset(Map<String, byte[]> previewFiles, String assetId) throws IOException;

  protected abstract void handleAdapter(String document, String adapterId) throws JsonProcessingException;

  protected abstract void handleChart(String document, String dataViewId) throws JsonProcessingException;

  protected abstract void handleDashboard(String document, String dashboardId) throws JsonProcessingException;

  protected abstract void handleDataSource(String document, String dataSourceId) throws JsonProcessingException;

  protected abstract void handlePipeline(String document, String pipelineId) throws JsonProcessingException;

  protected abstract void handleDatasetMetadata(String document, String datasetMetadataId)
      throws JsonProcessingException;

  protected abstract void handleFile(String document, String fileMetadataId, Map<String, byte[]> zipContent)
      throws IOException;

  protected abstract void handleLabel(String document, String labelId)
      throws JsonProcessingException;

  protected abstract void handleSite(String document, String siteId)
      throws JsonProcessingException;

  protected abstract void handleGenericStorageDocument(String document, String datasetMetadataId)
      throws JsonProcessingException;

  protected abstract T getReturnObject();

  protected abstract void afterResourcesCreated();

  private void handleGenericStorageDocumentByType(String document, String documentId) throws JsonProcessingException {
    Map<String, Object> genericStorageDocument = this.defaultMapper.readValue(document, new TypeReference<>() {
    });
    var appDocType = genericStorageDocument.get(APP_DOC_TYPE_FIELD);

    if (LABELS_APP_DOC_TYPE.equals(appDocType)) {
      handleLabel(document, documentId);
    } else if (SITES_APP_DOC_TYPE.equals(appDocType)) {
      handleSite(document, documentId);
    } else {
      handleGenericStorageDocument(document, documentId);
    }
  }
}
