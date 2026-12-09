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

package org.apache.streampipes.service.core.migrations.v099;

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.service.core.migrations.Migration;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Dataset sinks used to sanitize their dataset name for the time series storage before they registered the dataset,
 * so a sink configured with "a?b" owns the dataset "a_b". Sinks now register the name as configured. This migration
 * rewrites the configured name of such sinks to the name of their existing dataset, so that they keep writing to it
 * instead of creating a second dataset.
 * <p>
 * Only sinks that were configured before sinks could be bound to a dataset are touched: they are the ones without
 * the dataset ID property. A sink configured afterwards carries the property and means its name literally, so its
 * name is never rewritten, even if a dataset with the sanitized name exists. Once the sink migration of the
 * extension service or a pipeline start has added the property, a sink is no longer considered here.
 * <p>
 * Core migrations run while the core starts, before extension services can register and migrate their sinks, so
 * every legacy sink is seen on the first start after the upgrade. A pipeline whose update fails in that run is
 * reported; it is only picked up again if its sinks still lack the property at the next start.
 */
public class AlignDatasetSinkNamesMigration implements Migration {

  private static final Logger LOG = LoggerFactory.getLogger(AlignDatasetSinkNamesMigration.class);

  private final IPipelineStorage pipelineStorage;
  private final IDatasetMetadataStorage datasetStorage;
  private final UnaryOperator<String> legacyNameSanitizer;

  /**
   * @param legacyNameSanitizer the rule of the active time series storage that sinks applied to their dataset name
   */
  public AlignDatasetSinkNamesMigration(IPipelineStorage pipelineStorage,
                                        IDatasetMetadataStorage datasetStorage,
                                        UnaryOperator<String> legacyNameSanitizer) {
    this.pipelineStorage = pipelineStorage;
    this.datasetStorage = datasetStorage;
    this.legacyNameSanitizer = legacyNameSanitizer;
  }

  @Override
  public boolean shouldExecute() {
    var datasetNames = findDatasetNames();
    return pipelineStorage.findAll()
        .stream()
        .anyMatch(pipeline -> !findSinksToAlign(pipeline, datasetNames).isEmpty());
  }

  @Override
  public void executeMigration() throws IOException {
    var datasetNames = findDatasetNames();
    var failedPipelines = new ArrayList<String>();
    for (var pipeline : pipelineStorage.findAll()) {
      var sinksToAlign = findSinksToAlign(pipeline, datasetNames);
      if (!sinksToAlign.isEmpty()) {
        try {
          sinksToAlign.forEach(sink -> findLegacyDatasetName(sink, datasetNames)
              .ifPresent(datasetName -> DatasetSinkBinding.setDatasetName(sink, datasetName)));
          pipelineStorage.updateElement(pipeline);
        } catch (RuntimeException e) {
          LOG.error("Could not align the dataset sink names of pipeline '{}' ({})",
              pipeline.getName(), pipeline.getPipelineId(), e);
          failedPipelines.add(pipeline.getPipelineId());
        }
      }
    }
    if (!failedPipelines.isEmpty()) {
      throw new IOException(
          ("Could not align the dataset sink names of the pipelines %s. They are aligned on the next start only if "
              + "their sinks were not migrated or started in between; otherwise set the dataset name of these sinks "
              + "to the name of their existing dataset before starting them")
              .formatted(failedPipelines));
    }
  }

  private List<DataSinkInvocation> findSinksToAlign(Pipeline pipeline, Set<String> datasetNames) {
    return DatasetSinkBinding.datasetSinks(pipeline)
        .stream()
        .filter(sink -> findLegacyDatasetName(sink, datasetNames).isPresent())
        .toList();
  }

  /**
   * Returns the name of the dataset a legacy sink created under its sanitized name, empty if the sink is not a
   * legacy sink, if a dataset with exactly the configured name exists or if there is no dataset with the sanitized
   * name either.
   */
  private Optional<String> findLegacyDatasetName(DataSinkInvocation sink, Set<String> datasetNames) {
    if (DatasetSinkBinding.hasDatasetIdProperty(sink)) {
      return Optional.empty();
    }
    return DatasetSinkBinding.getDatasetName(sink)
        .filter(name -> !datasetNames.contains(name))
        .map(legacyNameSanitizer)
        .filter(datasetNames::contains);
  }

  private Set<String> findDatasetNames() {
    return datasetStorage.findAll()
        .stream()
        .map(DatasetMetadata::getMeasureName)
        .filter(name -> name != null)
        .collect(Collectors.toSet());
  }

  @Override
  public String getDescription() {
    return "Align the dataset name of dataset sinks with the dataset they created under a sanitized name";
  }
}
