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

package org.apache.streampipes.manager.pipeline;

import org.apache.streampipes.audit.api.AuditOutcome;
import org.apache.streampipes.audit.events.pipeline.PipelineAuditRecorder;
import org.apache.streampipes.commons.random.UUIDGenerator;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.execution.PipelineExecutor;
import org.apache.streampipes.manager.permission.PermissionManager;
import org.apache.streampipes.manager.pipeline.update.DatasetSinkRetargeting;
import org.apache.streampipes.manager.storage.PipelineStorageService;
import org.apache.streampipes.model.base.NamedStreamPipesEntity;
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class PipelineManager {

  private final SpResourceManager resourceManager;
  private final IPipelineStorage pipelineStorage;
  private final PipelineAuditRecorder pipelineAudit;

  public PipelineManager(SpResourceManager resourceManager) {
    this.pipelineStorage = resourceManager.managePipelines().getDb();
    this.resourceManager = resourceManager;
    this.pipelineAudit = new PipelineAuditRecorder(resourceManager.getAuditService());
  }

  /**
   * Returns all pipelines
   *
   * @return all pipelines
   */
  public List<Pipeline> getAllPipelines() {
    return pipelineStorage.findAll();
  }

  /**
   * Returns the stored pipeline with the given pipeline id
   *
   * @param pipelineId id of pipeline
   * @return pipeline resulting pipeline with given id
   */
  public Pipeline getPipeline(String pipelineId) {
    return pipelineStorage.getElementById(pipelineId);
  }

  /**
   * Applies an edit to a stored pipeline that is not running: its elements, name and description are replaced by
   * the edited ones. A dataset sink whose dataset name was edited is unbound first, so that it writes to the
   * dataset with the new name. The pipeline is not stored here.
   */
  public void applyEdit(Pipeline storedPipeline,
                        Pipeline editedPipeline) {
    DatasetSinkRetargeting.unbindRetargetedSinks(storedPipeline, editedPipeline);
    storedPipeline.setStreams(editedPipeline.getStreams());
    storedPipeline.setSepas(editedPipeline.getSepas());
    storedPipeline.setActions(editedPipeline.getActions());
    storedPipeline.setName(editedPipeline.getName());
    storedPipeline.setDescription(editedPipeline.getDescription());
  }

  /**
   * Adds a new pipeline for the user with the username to the storage
   *
   * @param principalSid the ID of the owner principal
   * @param pipeline     to be added
   * @return pipelineId of the stored pipeline
   */
  public String addPipeline(
      String principalSid,
      Pipeline pipeline
  ) {

    String pipelineId = Objects.isNull(pipeline.getPipelineId())
        ? UUIDGenerator.generateUuid()
        : pipeline.getPipelineId();
    try {
      preparePipelineBasics(principalSid, pipeline, pipelineId);
      DatasetSinkRetargeting.unbindRetargetedSinks(pipeline, resourceManager.manageDataLakeMeasures().getDb());
      new PipelineStorageService(pipelineStorage, pipeline).addPipeline();

      Permission permission = new PermissionManager().makePermission(pipeline, principalSid);
      resourceManager.managePermissions().create(permission);

      pipelineAudit.created(principalSid, pipelineId, AuditOutcome.SUCCEEDED);
      return pipelineId;
    } catch (RuntimeException e) {
      pipelineAudit.created(principalSid, pipelineId, AuditOutcome.FAILED);
      throw e;
    }
  }

  /**
   * Starts all processing elements of the pipeline with the pipelineId
   *
   * @param pipelineId of pipeline to be started
   * @return pipeline status of the start operation
   */
  public PipelineOperationStatus startPipeline(String pipelineId,
                                                      ExtensionServiceRequestManager requestManager) {
    return startPipeline(pipelineId, requestManager, null);
  }

  public PipelineOperationStatus startPipeline(String pipelineId,
                                               ExtensionServiceRequestManager requestManager,
                                               String actor) {
    Pipeline pipeline = getPipeline(pipelineId);
    try {
      var status = new PipelineExecutor(pipeline, requestManager, resourceManager).startPipeline();
      pipelineAudit.started(actor, pipelineId, outcome(status));
      return status;
    } catch (RuntimeException e) {
      pipelineAudit.started(actor, pipelineId, AuditOutcome.FAILED);
      throw e;
    }
  }

  /**
   * Stops all processing elements of the pipeline
   *
   * @param pipelineId of pipeline to be stopped
   * @param forceStop  when it is true, the pipeline is stopped, even if not all
   *                   processing element
   *                   containers could be reached
   * @return pipeline status of the start operation
   */
  public PipelineOperationStatus stopPipeline(
      String pipelineId,
      boolean forceStop,
      ExtensionServiceRequestManager requestManager
  ) {
    return stopPipeline(pipelineId, forceStop, requestManager, null);
  }

  public PipelineOperationStatus stopPipeline(
      String pipelineId,
      boolean forceStop,
      ExtensionServiceRequestManager requestManager,
      String actor
  ) {
    Pipeline pipeline = getPipeline(pipelineId);
    try {
      var status = new PipelineExecutor(pipeline, requestManager, resourceManager).stopPipeline(forceStop);
      pipelineAudit.stopped(actor, pipelineId, outcome(status), forceStop);
      return status;
    } catch (RuntimeException e) {
      pipelineAudit.stopped(actor, pipelineId, AuditOutcome.FAILED, forceStop);
      throw e;
    }
  }

  /**
   * Deletes the pipeline with the pipeline Id
   *
   * @param pipelineId of pipeline to be deleted
   */
  public void deletePipeline(String pipelineId) {
    var pipelineCrudResourceManager = resourceManager.managePipelines();

    var pipeline = getPipeline(pipelineId);
    if (Objects.nonNull(pipeline)) {
      pipelineCrudResourceManager.delete(pipelineId);
    }
  }

  public List<PipelineOperationStatus> stopAllPipelines(boolean forceStop,
                                                               ExtensionServiceRequestManager requestManager) {
    List<PipelineOperationStatus> status = new ArrayList<>();
    List<Pipeline> pipelines = pipelineStorage.findAll();

    pipelines.forEach(p -> {
      if (p.isRunning()) {
        status.add(new PipelineExecutor(p, requestManager, resourceManager).stopPipeline(forceStop));
      }
    });
    return status;
  }

  /**
   * Checks for the pipelines that contain the processing element
   *
   * @param elementId the id of the processing Element
   * @return all pipelines containing the element
   */
  public List<Pipeline> getPipelinesContainingElements(String elementId) {
    return getAllPipelines()
                          .stream()
                          .filter(pipeline -> mergePipelineElement(pipeline)
                              .anyMatch(el -> el.getElementId()
                                                .equals(elementId)))
                          .collect(Collectors.toList());
  }

  private Stream<? extends NamedStreamPipesEntity> mergePipelineElement(Pipeline pipeline) {
    return Stream.concat(
        Stream.concat(
            pipeline.getStreams()
                    .stream(),
            pipeline.getSepas()
                    .stream()
        ),
        pipeline.getActions()
                .stream()
    );
  }

  private AuditOutcome outcome(PipelineOperationStatus status) {
    return status.isSuccess() ? AuditOutcome.SUCCEEDED : AuditOutcome.FAILED;
  }

  private void preparePipelineBasics(
      String username,
      Pipeline pipeline,
      String pipelineId
  ) {
    pipeline.setPipelineId(pipelineId);
    pipeline.setRunning(false);
    pipeline.setHealthStatus(PipelineHealthStatus.OK);
    pipeline.setCreatedByUser(username);
    pipeline.setCreatedAt(new Date().getTime());
  }
}
