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

package org.apache.streampipes.manager.execution.task;

import org.apache.streampipes.commons.prometheus.pipelines.PipelinesStats;
import org.apache.streampipes.manager.execution.PipelineExecutionInfo;
import org.apache.streampipes.manager.pipeline.PipelineElementUserCleaner;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Date;
import java.util.List;
import java.util.Objects;

public class StorePipelineStatusTask implements PipelineExecutionTask {

  private static final Logger LOG = LoggerFactory.getLogger(StorePipelineStatusTask.class);

  private final boolean start;
  private final boolean forceStop;
  private final PipelinesStats pipelinesStats = new PipelinesStats();
  private final IPipelineStorage pipelineStorage;

  public StorePipelineStatusTask(SpResourceManager resourceManager,
                                 boolean start,
                                 boolean forceStop) {
    this.start = start;
    this.forceStop = forceStop;
    this.pipelineStorage = resourceManager.managePipelines().getDb();
  }

  @Override
  public boolean shouldExecute(PipelineExecutionInfo executionInfo) {
    return executionInfo.isOperationSuccessful() || forceStop;
  }

  @Override
  public void executeTask(Pipeline pipeline,
                          PipelineExecutionInfo executionInfo) {
    if (this.start) {
      pipeline.setHealthStatus(PipelineHealthStatus.OK);
      pipeline.setPipelineNotifications(List.of());
      setPipelineStarted(pipeline);
    } else {
      setPipelineStopped(pipeline);
    }
  }

  private void setPipelineStarted(Pipeline pipeline) {
    pipeline.setRunning(true);
    pipeline.setStartedAt(new Date().getTime());
    PipelineElementUserCleaner.clearCorrespondingUsers(pipeline);
    pipelinesStats.updatePipelineRunningState(pipeline.getElementId(),pipeline.getName()
                                                                  ,  true);
    pipelinesStats.updatePipelineHealthState(pipeline.getElementId(),pipeline.getName(), pipeline.getHealthStatus().toString());
    try {
      pipelineStorage.updateElement(pipeline);
    } catch (StorageConflictException conflict) {
      storeOnLatestRevision(pipeline, conflict);
    }
  }

  /**
   * The stored pipeline changed while it was starting. The pipeline is running by now, so its state is stored on top
   * of the latest revision instead of being dropped: a pipeline that runs but is stored as stopped could not be
   * stopped anymore.
   * <p>
   * The started pipeline is stored as a whole, because the start resolved the endpoints and group IDs that are
   * needed to stop it. The one change that is expected during a start is the rename of a dataset the pipeline
   * writes to, which rewrites the dataset name of its sinks; that name is taken over from the latest revision.
   * Any other change that was stored during the start is replaced by the started pipeline.
   */
  private void storeOnLatestRevision(Pipeline pipeline,
                                     StorageConflictException conflict) {
    var latest = pipelineStorage.getElementById(pipeline.getElementId());
    if (latest == null) {
      LOG.error("Could not store the state of pipeline {}, it no longer exists", pipeline.getPipelineId(), conflict);
      return;
    }
    LOG.warn("Pipeline {} was changed while it was starting, storing its state on the latest revision",
        pipeline.getPipelineId());
    keepRenamedDatasetNames(pipeline, latest);
    pipeline.setRev(latest.getRev());
    try {
      pipelineStorage.updateElement(pipeline);
    } catch (StorageConflictException secondConflict) {
      LOG.error("Could not update pipeline {}", pipeline.getPipelineId(), secondConflict);
    }
  }

  /**
   * Takes over the dataset name of every sink that is bound to the same dataset in both revisions.
   */
  private void keepRenamedDatasetNames(Pipeline pipeline,
                                       Pipeline latest) {
    var latestSinks = DatasetSinkBinding.datasetSinks(latest);
    DatasetSinkBinding.datasetSinks(pipeline).forEach(sink -> {
      var datasetId = DatasetSinkBinding.getDatasetId(sink);
      latestSinks
          .stream()
          .filter(latestSink -> Objects.equals(latestSink.getElementId(), sink.getElementId()))
          .filter(latestSink -> datasetId.isPresent() && DatasetSinkBinding.getDatasetId(latestSink).equals(datasetId))
          .findFirst()
          .flatMap(DatasetSinkBinding::getDatasetName)
          .ifPresent(datasetName -> DatasetSinkBinding.setDatasetName(sink, datasetName));
    });
  }

  private void setPipelineStopped(Pipeline pipeline) {
    pipeline.setRunning(false);
    PipelineElementUserCleaner.clearCorrespondingUsers(pipeline);
    pipelinesStats.updatePipelineRunningState(pipeline.getElementId(),pipeline.getName()
                                                                  , false);
    pipelinesStats.updatePipelineHealthState(
        pipeline.getElementId(),
        pipeline.getName(),
        getHealthStatus(pipeline).toString()
    );
    pipelineStorage.updateElement(pipeline);
  }

  private PipelineHealthStatus getHealthStatus(Pipeline pipeline) {
    if (pipeline.getHealthStatus() == null) {
      pipeline.setHealthStatus(PipelineHealthStatus.OK);
    }

    return pipeline.getHealthStatus();
  }
}
