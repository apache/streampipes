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

package org.apache.streampipes.rest.impl;

import org.apache.streampipes.audit.api.AuditOutcome;
import org.apache.streampipes.audit.events.pipeline.PipelineAuditRecorder;
import org.apache.streampipes.commons.exceptions.NoSuitableSepasAvailableException;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.event.PipelineDeletedEvent;
import org.apache.streampipes.manager.event.PipelineSavedEvent;
import org.apache.streampipes.manager.execution.status.PipelineStatusManager;
import org.apache.streampipes.manager.matching.PipelineVerificationHandlerV2;
import org.apache.streampipes.manager.matching.output.OutputSchemaUnavailableException;
import org.apache.streampipes.manager.pipeline.PipelineEditChanges;
import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.manager.pipeline.compact.CompactPipelineManagement;
import org.apache.streampipes.manager.pipeline.update.ChartSchemaUpdateCoordinator;
import org.apache.streampipes.manager.pipeline.update.DatasetSinkRetargeting;
import org.apache.streampipes.manager.pipeline.update.MeasurementUpdateManagement;
import org.apache.streampipes.manager.recommender.ElementRecommender;
import org.apache.streampipes.manager.storage.PipelineStorageService;
import org.apache.streampipes.model.client.user.DefaultPrivilege;
import org.apache.streampipes.model.dataset.MeasurementUpdateInfo;
import org.apache.streampipes.model.message.ErrorMessage;
import org.apache.streampipes.model.message.Message;
import org.apache.streampipes.model.message.Notification;
import org.apache.streampipes.model.message.NotificationType;
import org.apache.streampipes.model.message.Notifications;
import org.apache.streampipes.model.message.PipelineStatusMessage;
import org.apache.streampipes.model.message.SuccessMessage;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementRecommendationMessage;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.model.pipeline.PipelineSummaryDto;
import org.apache.streampipes.model.pipeline.compact.CompactPipeline;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.resource.management.DataProcessorResourceManager;
import org.apache.streampipes.resource.management.DataSinkResourceManager;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.rest.shared.exception.SpMessageException;
import org.apache.streampipes.rest.shared.exception.SpNotificationException;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;

import com.google.gson.JsonSyntaxException;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/v2/pipelines")
@Component
public class PipelineResource extends AbstractAuthGuardedRestResource {

  private static final Logger LOG = LoggerFactory.getLogger(PipelineResource.class);

  private final CompactPipelineManagement compactPipelineManagement;
  private final ExtensionServiceRequestManager requestManager;
  private final MeasurementUpdateManagement measurementUpdateManagement;
  private final PipelineManager pipelineManager;
  private final DataProcessorResourceManager dataProcessorResourceManager;
  private final DataSinkResourceManager dataSinkResourceManager;
  private final PipelineAuditRecorder pipelineAudit;
  private final SpResourceManager resourceManager;
  private final IPipelineElementDescriptionStorage descriptionStorage;
  private final ApplicationEventPublisher eventPublisher;

  public PipelineResource(ExtensionServiceRequestManager requestManager,
                          SpResourceManager resourceManager,
                          IChartStorage chartStorage,
                          IPipelineElementDescriptionStorage descriptionStorage,
                          ApplicationEventPublisher eventPublisher) {
    this.resourceManager = resourceManager;
    this.descriptionStorage = descriptionStorage;
    this.eventPublisher = eventPublisher;
    this.compactPipelineManagement = new CompactPipelineManagement(
        resourceManager.getServiceDiscovery(),
        descriptionStorage,
        requestManager
    );
    this.requestManager = requestManager;
    this.measurementUpdateManagement = new MeasurementUpdateManagement(
        resourceManager.managePipelines().getDb(),
        resourceManager.manageDataLakeMeasures().getDb(),
        new ChartSchemaUpdateCoordinator(chartStorage, resourceManager.manageDataLakeMeasures().getDb())
    );
    this.pipelineManager = new PipelineManager(resourceManager);
    this.dataProcessorResourceManager = resourceManager.manageDataProcessors();
    this.dataSinkResourceManager = resourceManager.manageDataSinks();
    this.pipelineAudit = new PipelineAuditRecorder(resourceManager.getAuditService());
  }

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get all pipelines of the current user", tags = {"Pipeline"}, responses = {
      @ApiResponse(content = {
          @Content(
              mediaType = "application/json",
              array = @ArraySchema(schema = @Schema(implementation = Pipeline.class))
          )})})
  @PreAuthorize("this.hasReadAuthority()")
  @PostFilter("hasPermission(filterObject.pipelineId, 'READ')")
  public List<Pipeline> get() {
    return pipelineManager.getAllPipelines();
  }

  @GetMapping(path = "/summary", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority()")
  public ResourceSummaryDto<PipelineSummaryDto> getPipelineSummary() {
    return resourceManager.managePipelines().getSummary(getAuthentication());
  }


  @GetMapping(
      path = "{pipelineId}/status",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get the pipeline status of a given pipeline",
             description = "Returns up to five recent status messages for the requested pipeline. "
                 + "Returns an empty list when no messages are available.",
             tags = {"Pipeline"})
  @PreAuthorize("this.hasReadAuthority() and hasPermission(#pipelineId, 'READ')")
  public List<PipelineStatusMessage> getPipelineStatus(@PathVariable("pipelineId") String pipelineId) {
    requirePipeline(pipelineId);
    return PipelineStatusManager.getPipelineStatus(pipelineId, 5);
  }

  @DeleteMapping(
      path = "/{pipelineId}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Delete a pipeline with a given id", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority() and hasPermission(#pipelineId, 'WRITE')")
  public Message delete(@PathVariable("pipelineId") String pipelineId) {
    requireIndependentPipeline(pipelineId);
    pipelineManager.deletePipeline(pipelineId);
    eventPublisher.publishEvent(new PipelineDeletedEvent(pipelineId));
    return Notifications.success("Pipeline deleted");
  }

  @GetMapping(path = "/{pipelineId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Get a specific pipeline with the given id", tags = {"Pipeline"})
  @PreAuthorize("this.hasReadAuthority() and hasPermission(#pipelineId, 'READ')")
  public ResponseEntity<Pipeline> getElement(@PathVariable("pipelineId") String pipelineId) {
    return ok(requirePipeline(pipelineId));
  }

  @GetMapping(path = "/{pipelineId}/start", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Start the pipeline with the given id", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority() and hasPermission(#pipelineId, 'WRITE')")
  public ResponseEntity<?> start(@PathVariable("pipelineId") String pipelineId) {
    requirePipeline(pipelineId);
    try {
      PipelineOperationStatus status = pipelineManager.startPipeline(
          pipelineId, requestManager, getAuthenticatedUserSid());

      return ok(status);
    } catch (Exception e) {
      LOG.error(e.getMessage());
      return statusMessage(Notifications.error(NotificationType.UNKNOWN_ERROR));
    }
  }

  @GetMapping(path = "/{pipelineId}/stop", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Stop the pipeline with the given id", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority() and hasPermission(#pipelineId, 'WRITE')")
  public ResponseEntity<?> stop(@PathVariable("pipelineId") String pipelineId,
                                @RequestParam(value = "forceStop", defaultValue = "false") boolean forceStop) {
    requirePipeline(pipelineId);
    try {
      PipelineOperationStatus status = pipelineManager.stopPipeline(
          pipelineId, forceStop, requestManager, getAuthenticatedUserSid());
      return ok(status);
    } catch (Exception e) {
      LOG.error(e.getMessage());
      return constructErrorMessage(new Notification(NotificationType.UNKNOWN_ERROR.title(),
          NotificationType.UNKNOWN_ERROR.description(), e.getMessage()));
    }
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Store a new pipeline", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<SuccessMessage> addPipeline(@RequestBody Pipeline pipeline) {

    if (!PipelineResourceManager.isIndependent(pipeline)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only a parent can create an output pipeline");
    }
    String pipelineId = pipelineManager.addPipeline(getAuthenticatedUserSid(), pipeline);
    eventPublisher.publishEvent(new PipelineSavedEvent(pipelineId));
    SuccessMessage message = Notifications.success("Pipeline stored");
    message.addNotification(new Notification("id", pipelineId));
    return ok(message);
  }

  @PostMapping(
      path = "compact",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Convert a pipeline to the compact model", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<CompactPipeline> convertToCompactPipeline(@RequestBody Pipeline pipeline) {
    return ok(compactPipelineManagement.convertPipeline(pipeline));
  }

  @PutMapping(
      path = "/{pipelineId}/pipeline-migration-preflight",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Check migration warnings for an existing pipeline update", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority() and hasPermission(#pipelineId, 'WRITE')")
  public ResponseEntity<List<MeasurementUpdateInfo>> performPipelineMigrationPreflight(
      @PathVariable("pipelineId") String pipelineId,
      @RequestBody Pipeline pipeline) {
    return ok(measurementUpdateManagement.checkPipelineMigrations(pipelineId, pipeline));
  }

  @PostMapping(
      path = "/recommend/{recId}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Hidden
  @PreAuthorize("this.hasWriteAuthority()")
  @PostAuthorize("hasPermission(returnObject, 'READ')")
  public PipelineElementRecommendationMessage recommend(@RequestBody Pipeline pipeline,
                                                        @PathVariable("recId") String baseRecElement) {
    try {
      return new ElementRecommender(
          resourceManager.getServiceDiscovery(),
          pipeline, baseRecElement, requestManager, dataProcessorResourceManager, dataSinkResourceManager, descriptionStorage
      ).findRecommendedElements();
    } catch (JsonSyntaxException e) {
      throw new SpNotificationException(
          HttpStatus.BAD_REQUEST,
          new Notification(NotificationType.UNKNOWN_ERROR,
              e.getMessage())
      );
    } catch (NoSuitableSepasAvailableException e) {
      throw new SpNotificationException(
          HttpStatus.BAD_REQUEST,
          new Notification(NotificationType.NO_SEPA_FOUND,
              e.getMessage())
      );
    } catch (Exception e) {
      LOG.error(e.getMessage());
      throw new SpMessageException(
          HttpStatus.INTERNAL_SERVER_ERROR,
          new ErrorMessage(new Notification(NotificationType.UNKNOWN_ERROR, e.getMessage())));
    }
  }

  @PostMapping(
      path = "/validate",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @Hidden
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<?> validatePipeline(@RequestBody Pipeline pipeline) {
    try {
      return ok(new PipelineVerificationHandlerV2(resourceManager.getServiceDiscovery(), pipeline, requestManager).verifyPipeline());
    } catch (OutputSchemaUnavailableException e) {
      LOG.warn("Could not validate pipeline because the output schema for {} is unavailable", e.getAppId(), e);
      return serverError(new Notification(
          "Extension unavailable",
          "Pipeline validation requires an extension that is currently unavailable.",
          e.getAppId()
      ));
    } catch (JsonSyntaxException e) {
      return badRequest(new Notification(NotificationType.UNKNOWN_ERROR, e.getMessage()));
    } catch (Exception e) {
      LOG.error(e.getMessage());
      return serverError(new Notification(NotificationType.UNKNOWN_ERROR, e.getMessage()));
    }
  }

  @PutMapping(
      path = "/{pipelineId}",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Update an existing pipeline", tags = {"Pipeline"})
  @PreAuthorize("this.hasWriteAuthority() and hasPermission(#pipelineId, 'WRITE')")
  public ResponseEntity<SuccessMessage> updatePipeline(@PathVariable("pipelineId") String pipelineId,
                                                       @RequestBody Pipeline pipeline) {
    Pipeline storedPipeline = requireIndependentPipeline(pipelineId);
    Pipeline pipelineBeforeUpdate = storedPipeline.clone();
    if (!storedPipeline.isRunning()) {
      DatasetSinkRetargeting.unbindRetargetedSinks(storedPipeline, pipeline);
      storedPipeline.setStreams(pipeline.getStreams());
      storedPipeline.setSepas(pipeline.getSepas());
      storedPipeline.setActions(pipeline.getActions());
      storedPipeline.setName(pipeline.getName());
      storedPipeline.setDescription(pipeline.getDescription());
    }
    storedPipeline.setCreatedAt(System.currentTimeMillis());
    storedPipeline.setHealthStatus(pipeline.getHealthStatus());
    storedPipeline.setPipelineNotifications(pipeline.getPipelineNotifications());
    storedPipeline.setValid(pipeline.isValid());
    var changes = new PipelineEditChanges().detect(pipelineBeforeUpdate, storedPipeline);
    try {
      new PipelineStorageService(resourceManager.managePipelines().getDb(), storedPipeline).updatePipeline();
      pipelineAudit.edited(getAuthenticatedUserSid(), pipelineId, AuditOutcome.SUCCEEDED, changes);
    } catch (RuntimeException e) {
      pipelineAudit.edited(getAuthenticatedUserSid(), pipelineId, AuditOutcome.FAILED, changes);
      throw e;
    }
    eventPublisher.publishEvent(new PipelineSavedEvent(pipelineId));
    SuccessMessage message = Notifications.success("Pipeline modified");
    message.addNotification(new Notification("id", pipelineId));
    return ok(message);
  }

  @GetMapping(
      produces = MediaType.APPLICATION_JSON_VALUE,
      path = "/contains/{elementId}")
  @Operation(summary = "Returns all pipelines that contain the element with the elementId", tags = {
      "Pipeline"}, responses = {@ApiResponse(content = {
      @Content(mediaType = "application/json",
          array = @ArraySchema(schema = @Schema(implementation = Pipeline.class)))})})
  @PreAuthorize("this.hasReadAuthority()")
  @PostFilter("hasPermission(filterObject.pipelineId, 'READ')")
  public List<Pipeline> getPipelinesContainingElement(@PathVariable("elementId") String elementId) {
    return pipelineManager.getPipelinesContainingElements(elementId);
  }

  private Pipeline requireIndependentPipeline(String pipelineId) {
    var pipeline = requirePipeline(pipelineId);
    if (pipeline.isManaged()) {
      throw new ResponseStatusException(NOT_FOUND, "Pipeline with " + pipelineId + " not found.");
    }
    return pipeline;
  }

  private Pipeline requirePipeline(String pipelineId) {
    var pipeline = pipelineManager.getPipeline(pipelineId);
    if (pipeline == null) {
      throw new ResponseStatusException(NOT_FOUND, "Pipeline with " + pipelineId + " not found.");
    }
    return pipeline;
  }

  public boolean hasReadAuthority() {
    return isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_READ_PIPELINE_VALUE);
  }

  /**
   * required by Spring expression
   */
  public boolean hasWriteAuthority() {
    return isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_WRITE_PIPELINE_VALUE);
  }

}
