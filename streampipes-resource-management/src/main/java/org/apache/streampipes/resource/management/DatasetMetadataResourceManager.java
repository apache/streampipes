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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.dataset.DatasetSummaryDto;
import org.apache.streampipes.model.dataset.RetentionTimeConfig;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.resource.management.permission.SpPermissionEvaluator;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

public class DatasetMetadataResourceManager extends AbstractResourceManager<IDatasetMetadataStorage> {

  private final IPipelineStorage pipelineStorage;
  private final SpPermissionEvaluator permissionEvaluator;

  public DatasetMetadataResourceManager(IDatasetMetadataStorage datasetStorage,
                                        IPipelineStorage pipelineStorage,
                                        PermissionResourceManager permissionResourceManager) {
    super(datasetStorage);
    this.pipelineStorage = pipelineStorage;
    this.permissionEvaluator = new SpPermissionEvaluator(permissionResourceManager.getDb());
  }

  public ResourceSummaryDto<DatasetSummaryDto> getSummary(Authentication auth) {
    var visiblePipelines = getVisiblePipelines(auth);
    var datasets = db.findAll().stream()
        .filter(measure -> canReadMeasure(auth, measure))
        .map(measure -> toSummary(measure, visiblePipelines))
        .toList();

    return new ResourceSummaryDto<>(datasets, datasets.size());
  }

  private DatasetSummaryDto toSummary(
      DatasetMetadata measure,
      List<Pipeline> visiblePipelines
  ) {
    var pipelinesOfMeasure = visiblePipelines.stream()
        .filter(pipeline -> writesTo(pipeline, measure))
        .toList();
    var pipelines = pipelinesOfMeasure.stream().map(Pipeline::getName).toList();
    var removable = pipelinesOfMeasure.stream().noneMatch(Pipeline::isRunning);
    var retentionConfigured = hasRetention(measure.getRetentionTime());
    var lastExport = getLastExport(measure.getRetentionTime());
    var lastRetentionStatus = getLastRetentionStatus(measure.getRetentionTime());

    return new DatasetSummaryDto(
        measure.getElementId(),
        measure.getMeasureName(),
        measure.getDescription(),
        retentionConfigured,
        lastExport,
        lastRetentionStatus,
        pipelines,
        removable
    );
  }

  /**
   * Returns one entry for each dataset sink of every pipeline: the pipeline identifier and name, the event schema
   * of the sink and the identifier and current name of the dataset it writes to. Sinks whose dataset does not exist
   * yet are omitted. Permissions are not checked here.
   */
  public List<DatasetMetadata> getPersistedDataStreams() {
    var resolver = new DatasetResolver(db);
    return pipelineStorage.findAll()
        .stream()
        .flatMap(pipeline -> DatasetSinkBinding.datasetSinks(pipeline)
            .stream()
            .flatMap(sink -> resolver.resolve(sink)
                .map(dataset -> toPersistedDataStream(pipeline, sink, dataset))
                .stream()))
        .toList();
  }

  private DatasetMetadata toPersistedDataStream(Pipeline pipeline,
                                                DataSinkInvocation sink,
                                                DatasetMetadata dataset) {
    var persistedDataStream = new DatasetMetadata();
    persistedDataStream.setEventSchema(sink.getInputStreams().get(0).getEventSchema());
    persistedDataStream.setPipelineId(pipeline.getPipelineId());
    persistedDataStream.setPipelineName(pipeline.getName());
    persistedDataStream.setElementId(dataset.getElementId());
    persistedDataStream.setMeasureName(dataset.getMeasureName());
    return persistedDataStream;
  }

  private boolean writesTo(Pipeline pipeline, DatasetMetadata measure) {
    return DatasetSinkBinding.datasetSinks(pipeline).stream()
        .map(new DatasetResolver(db)::resolve)
        .flatMap(Optional::stream)
        .anyMatch(dataset -> dataset.getElementId().equals(measure.getElementId()));
  }

  private List<Pipeline> getVisiblePipelines(Authentication auth) {
    return pipelineStorage.findAll().stream()
        .filter(pipeline -> permissionEvaluator.hasPermission(auth, pipeline.getPipelineId(), "READ"))
        .toList();
  }

  private boolean canReadMeasure(Authentication auth, DatasetMetadata measure) {
    return measure != null
        && measure.getElementId() != null
        && permissionEvaluator.hasPermission(auth, measure.getElementId(), "READ");
  }

  private boolean hasRetention(RetentionTimeConfig retentionTime) {
    return retentionTime != null && retentionTime.getDataRetentionConfig() != null;
  }

  private Boolean getLastRetentionStatus(RetentionTimeConfig retentionTime) {
    if (retentionTime == null
        || retentionTime.getRetentionExportConfig() == null
        || retentionTime.getRetentionExportConfig().getRetentionLog() == null
        || retentionTime.getRetentionExportConfig().getRetentionLog().isEmpty()) {
      return null;
    }

    var retentionLog = retentionTime.getRetentionExportConfig().getRetentionLog();
    return retentionLog.get(retentionLog.size() - 1).getStatus();
  }

  private String getLastExport(RetentionTimeConfig retentionTime) {
    if (retentionTime == null || retentionTime.getRetentionExportConfig() == null) {
      return null;
    }

    return retentionTime.getRetentionExportConfig().getLastExport();
  }
}
