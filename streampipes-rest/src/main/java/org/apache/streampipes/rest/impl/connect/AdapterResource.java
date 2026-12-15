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

package org.apache.streampipes.rest.impl.connect;

import org.apache.streampipes.audit.events.adapter.AdapterAuditRecorder;
import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.commons.prometheus.adapter.AdapterMetricsManager;
import org.apache.streampipes.connect.management.compact.PersistPipelineHandler;
import org.apache.streampipes.connect.management.management.AdapterMasterManagement;
import org.apache.streampipes.connect.management.management.AdapterUpdateManagement;
import org.apache.streampipes.connect.management.management.CompactAdapterManagement;
import org.apache.streampipes.connect.management.management.WorkerRestClient;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.event.AdapterDeletedEvent;
import org.apache.streampipes.manager.event.AdapterSavedEvent;
import org.apache.streampipes.manager.event.PipelineDeletedEvent;
import org.apache.streampipes.manager.execution.status.PipelineStatusManager;
import org.apache.streampipes.manager.pipeline.ManagedOutputService;
import org.apache.streampipes.manager.pipeline.ManagedOutputs;
import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.manager.pipeline.update.DataStreamDeletedEvent;
import org.apache.streampipes.manager.pipeline.update.DataStreamUpdateManagement;
import org.apache.streampipes.manager.template.instances.PersistDatasetPipelineTemplate;
import org.apache.streampipes.manager.util.GroundingUtils;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.client.user.DefaultPrivilege;
import org.apache.streampipes.model.client.user.DefaultRole;
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.connect.adapter.AdapterSummaryDto;
import org.apache.streampipes.model.connect.adapter.PipelineUpdateInfo;
import org.apache.streampipes.model.connect.adapter.compact.CompactAdapter;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.message.Message;
import org.apache.streampipes.model.message.Notification;
import org.apache.streampipes.model.message.Notifications;
import org.apache.streampipes.model.message.PipelineStatusMessage;
import org.apache.streampipes.model.message.SuccessMessage;
import org.apache.streampipes.model.monitoring.SpLogMessage;
import org.apache.streampipes.model.resource.ResourceSummaryDto;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.util.ElementIdGenerator;
import org.apache.streampipes.resource.management.PermissionResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.resource.management.permission.SpPermissionEvaluator;
import org.apache.streampipes.rest.security.AuthConstants;
import org.apache.streampipes.rest.shared.constants.SpMediaType;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.system.IExtensionsServiceStorage;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.apache.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v2/connect/master/adapters")
public class AdapterResource extends AbstractAdapterResource<AdapterMasterManagement> {

  private static final Logger LOG = LoggerFactory.getLogger(AdapterResource.class);
  private final ExtensionServiceRequestManager requestManager;
  private final ApplicationEventPublisher eventPublisher;
  private final PermissionResourceManager permissionResourceManager;
  private final PipelineManager pipelineManager;
  private final AdapterUpdateManagement adapterUpdateManagement;
  private final SpResourceManager resourceManager;
  private final IAdapterStorage adapterDescriptionStorage;

  @Autowired
  public AdapterResource(WorkerRestClient workerRestClient,
                         ExtensionServiceRequestManager requestManager,
                         ApplicationEventPublisher eventPublisher,
                         DataStreamUpdateManagement dataStreamUpdateManagement,
                         SpResourceManager resourceManager,
                         @Qualifier("adapterDescriptionStorage") IAdapterStorage adapterDescriptionStorage,
                         IExtensionsServiceStorage extensionsServiceStorage) {
    super(() -> new AdapterMasterManagement(
        resourceManager,
        AdapterMetricsManager.INSTANCE.getAdapterMetrics(),
        workerRestClient,
        extensionsServiceStorage,
        requestManager,
        new AdapterAuditRecorder(resourceManager.getAuditService())));
    this.requestManager = requestManager;
    this.resourceManager = resourceManager;
    this.adapterDescriptionStorage = adapterDescriptionStorage;
    this.eventPublisher = eventPublisher;
    this.permissionResourceManager = resourceManager.managePermissions();
    this.pipelineManager = new PipelineManager(
        resourceManager
    );
    this.adapterUpdateManagement = new AdapterUpdateManagement(
        managementService,
        resourceManager,
        dataStreamUpdateManagement
    );
  }

  public record SinkPreview(EventSchema schema, DataSinkInvocation sink) {
  }

  @PostMapping(path = "prepare-output-sink", consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority() and " + AuthConstants.HAS_WRITE_PIPELINE_PRIVILEGE)
  @Operation(summary = "Prepare a sink for an adapter output schema", tags = {"Adapters"})
  public ResponseEntity<DataSinkInvocation> prepareOutputSink(@RequestBody SinkPreview preview) {
    var stream = new SpDataStream();
    stream.setElementId("adapter-output-preview");
    stream.setDom("jsplumb_stream");
    stream.setEventSchema(preview.schema());
    stream.setEventGrounding(GroundingUtils.createEventGrounding());
    try {
      return ok(new ManagedOutputService(resourceManager, requestManager).prepareSink(stream, preview.sink()));
    } catch (IllegalArgumentException invalid) {
      return ResponseEntity.badRequest().build();
    }
  }

  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<? extends Message> addAdapter(@RequestBody AdapterDescription adapterDescription,
      @RequestParam(required = false) String persistDatasetName, @RequestParam(required = false) String timestampField) {
    return createAdapter(adapterDescription, List.of(), persistDatasetName, timestampField);
  }

  public record CreateAdapterRequest(AdapterDescription adapter, List<DataSinkInvocation> sinks) {
  }

  @PostMapping(path = "with-outputs", consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority() and " + AuthConstants.HAS_WRITE_PIPELINE_PRIVILEGE)
  @Operation(summary = "Create an adapter with output sinks", tags = {"Adapters"})
  public ResponseEntity<? extends Message> addWithOutputs(@RequestBody CreateAdapterRequest request) {
    if (request.adapter() == null || request.sinks() == null || request.sinks().stream().anyMatch(s -> s == null)) {
      return ResponseEntity.badRequest().build();
    }
    return createAdapter(request.adapter(), request.sinks(), null, null);
  }

  private ResponseEntity<? extends Message> createAdapter(AdapterDescription adapterDescription,
      List<DataSinkInvocation> sinks, String persistDatasetName, String timestampField) {
    if ((persistDatasetName != null || !sinks.isEmpty())
        && !isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_WRITE_PIPELINE_VALUE)) {
      return ResponseEntity.status(HttpStatus.SC_FORBIDDEN).build();
    }
    var principalSid = getAuthenticatedUserSid();
    var username = getAuthenticatedUsername();
    String adapterId;
    LOG.info("User: {} starts adapter {}", username, adapterDescription.getElementId());

    try {
      if (persistDatasetName != null) {
        sinks = List.of(new PersistPipelineHandler(resourceManager.getPipelineElementDescriptionStorage())
            .configure(adapterDescription, persistDatasetName, timestampField, new PersistDatasetPipelineTemplate().getTemplate()));
      }
      adapterId = ElementIdGenerator.makeElementId(adapterDescription);
      managementService.addAdapter(adapterDescription, adapterId, principalSid, sinks);
    } catch (AdapterException e) {
      LOG.error("Error while starting adapter with id {}", adapterDescription.getAppId(), e);
      return ok(Notifications.error(e.getMessage()));
    }

    publishEvent(new AdapterSavedEvent(adapterId));
    LOG.info("Stream adapter with id " + adapterId + " successfully added");
    return ok(Notifications.success(adapterId));
  }

  @PostMapping(path = "compact", consumes = {MediaType.APPLICATION_JSON_VALUE}, produces = {
      MediaType.APPLICATION_JSON_VALUE,
      SpMediaType.YAML,
      SpMediaType.YML
  })
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<?> convertToCompactAdapter(@RequestBody AdapterDescription adapterDescription)
      throws Exception {
    return ok(new CompactAdapterManagement(List.of(), adapterDescriptionStorage).convertToCompactAdapter(adapterDescription));
  }

  @PutMapping(produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority()")
  @Operation(summary = "Update an existing adapter",
             description = "Updates adapter configuration while retaining its associated data stream. "
                 + "Running adapters are restarted as part of the update.",
             tags = {"Adapters"},
             responses = {
                 @ApiResponse(responseCode = "200", description = "Adapter operation result"),
                 @ApiResponse(responseCode = "403", description = "Operation not permitted")
             })
  public ResponseEntity<?> updateAdapter(@RequestBody AdapterDescription adapterDescription) {
    return updateAdapter(adapterDescription, null);
  }

  public record UpdateAdapterRequest(AdapterDescription adapter, AdapterUpdateManagement.OutputUpdate outputs) {
  }

  @PutMapping(path = "with-outputs", consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority() and " + AuthConstants.HAS_WRITE_PIPELINE_PRIVILEGE)
  @Operation(summary = "Update an adapter and replace its output sinks", tags = {"Adapters"})
  public ResponseEntity<?> updateWithOutputs(@RequestBody UpdateAdapterRequest request) {
    var outputs = request.outputs();
    if (outputs == null || outputs.revision() == null || outputs.revision().isBlank()
        || outputs.sinks() == null || outputs.sinks().stream().anyMatch(s -> s == null)) {
      return ResponseEntity.badRequest().build();
    }
    return updateAdapter(request.adapter(), outputs);
  }

  private ResponseEntity<?> updateAdapter(AdapterDescription adapterDescription,
                                                        AdapterUpdateManagement.OutputUpdate outputs) {
    if (!canUpdateStoredAdapter(adapterDescription)) {
      return ResponseEntity.status(HttpStatus.SC_FORBIDDEN).build();
    }
    List<String> warnings;
    try {
      warnings = adapterUpdateManagement.updateAdapter(adapterDescription, getAuthenticatedUserSid(), outputs);
    } catch (StorageConflictException conflict) {
      return ResponseEntity.status(HttpStatus.SC_CONFLICT).body(SpLogMessage.from(conflict));
    } catch (IllegalArgumentException invalid) {
      return ResponseEntity.badRequest().body(SpLogMessage.from(invalid));
    } catch (AdapterException e) {
      LOG.error("Error while updating adapter with id {}", adapterDescription.getElementId(), e);
      return ok(Notifications.error("Could not update adapter"));
    }
    publishEvent(new AdapterSavedEvent(adapterDescription.getElementId()));

    return ok(operationResult(adapterDescription.getElementId(), warnings));
  }

  @PutMapping(path = "pipeline-migration-preflight", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize(AuthConstants.HAS_WRITE_ADAPTER_PRIVILEGE)
  @Operation(summary = "Preview pipeline migrations for an adapter update",
             description = "Returns pipeline changes associated with the proposed adapter schema. "
                 + "This operation does not persist the adapter update or restart pipelines.",
             tags = {"Adapters"},
             responses = {
                 @ApiResponse(responseCode = "200", description = "Pipeline migration preview"),
                 @ApiResponse(responseCode = "403", description = "Operation not permitted")
             })
  public ResponseEntity<List<PipelineUpdateInfo>> performPipelineMigrationPreflight(
      @RequestBody AdapterDescription adapterDescription) {
    if (!canUpdateStoredAdapter(adapterDescription)) {
      return ResponseEntity.status(HttpStatus.SC_FORBIDDEN).build();
    }
    var migrations = adapterUpdateManagement.checkPipelineMigrations(adapterDescription);

    return ok(migrations);
  }

  private boolean canUpdateStoredAdapter(AdapterDescription submitted) {
    if (submitted == null || submitted.getElementId() == null || submitted.getElementId().isBlank()) {
      return false;
    }
    var stored = resourceManager.manageAdapters().getDb().getElementById(submitted.getElementId());
    if (stored == null || stored.getCorrespondingDataStreamElementId() == null
        || stored.getCorrespondingDataStreamElementId().isBlank()
        || !stored.getCorrespondingDataStreamElementId().equals(submitted.getCorrespondingDataStreamElementId())) {
      LOG.warn("Adapter update or preflight rejected: missing adapter or changed stream association");
      return false;
    }
    return checkAdapterPermission(stored, "WRITE");
  }

  @GetMapping("/{id}/outputs")
  @PreAuthorize("this.hasReadAuthority()")
  @Operation(summary = "List adapter output sinks", tags = {"Adapters"})
  public ResponseEntity<ManagedOutputs> getOutputs(@PathVariable("id") String id) throws AdapterException {
    var adapter = managementService.getAdapter(id);
    if (!checkAdapterPermission(adapter, "READ")) {
      return ResponseEntity.notFound().build();
    }
    boolean editable = hasWriteAuthority() && checkAdapterPermission(adapter, "WRITE")
        && isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_WRITE_PIPELINE_VALUE);
    return ok(managementService.describeOutputs(adapter, editable));
  }

  @PutMapping("/{id}/outputs")
  @PreAuthorize("this.hasWriteAuthority() and " + AuthConstants.HAS_WRITE_PIPELINE_PRIVILEGE)
  @Operation(summary = "Change one sink without restarting the adapter", tags = {"Adapters"})
  public ResponseEntity<?> changeOutput(@PathVariable("id") String id, @RequestBody ManagedOutputs.Change change)
      throws AdapterException {
    var adapter = managementService.getAdapter(id);
    if (!checkAdapterPermission(adapter, "WRITE")) {
      return ResponseEntity.status(HttpStatus.SC_FORBIDDEN).build();
    }
    try {
      managementService.changeOutput(adapter, change);
      publishEvent(new AdapterSavedEvent(id));
      return ResponseEntity.noContent().build();
    } catch (StorageConflictException conflict) {
      return ResponseEntity.status(HttpStatus.SC_CONFLICT).body(SpLogMessage.from(conflict));
    } catch (IllegalArgumentException invalid) {
      return ResponseEntity.badRequest().body(SpLogMessage.from(invalid));
    }
  }

  @GetMapping("/{id}/outputs/{outputId}/status")
  @PreAuthorize("this.hasReadAuthority()")
  public ResponseEntity<List<PipelineStatusMessage>> getOutputStatus(@PathVariable("id") String id,
                                                                      @PathVariable("outputId") String outputId) throws AdapterException {
    var adapter = managementService.getAdapter(id);
    if (!checkAdapterPermission(adapter, "READ") || !managementService.hasOutput(adapter, outputId)) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(PipelineStatusManager.getPipelineStatus(outputId, 5));
  }

  @GetMapping(path = "/{id}", produces = {MediaType.APPLICATION_JSON_VALUE, SpMediaType.YAML, SpMediaType.YML})
  @PreAuthorize("this.hasReadAuthority()")
  public ResponseEntity<?> getAdapter(
      @PathVariable("id") String elementId,
      @RequestParam(value = "output", defaultValue = "full", required = false) String outputMode) {

    try {
      var adapterDescription = getAdapterDescription(elementId);

      // This check is done here because the adapter permission is checked based on
      // the corresponding data stream
      // and not based on the element id
      if (!checkAdapterPermission(adapterDescription, "READ")) {
        LOG.error("User is not allowed to read adapter {}", elementId);
        return ResponseEntity.status(HttpStatus.SC_UNAUTHORIZED)
            .build();
      }

      if (outputMode.equalsIgnoreCase("compact")) {
        return ok(toCompactAdapterDescription(adapterDescription));
      } else {
        return ok(adapterDescription);
      }
    } catch (AdapterException e) {
      LOG.error("Error while getting adapter with id {}", elementId, e);
      return fail();
    } catch (Exception e) {
      LOG.error("Error while transforming adapter {}", elementId, e);
      return fail();
    }
  }

  /**
   * Checks if the current user has the permission to read the adapter
   */
  private boolean checkAdapterPermission(AdapterDescription adapterDescription,
                                         String permission) {
    var spPermissionEvaluator = new SpPermissionEvaluator(resourceManager.managePermissions().getDb());
    var authentication = SecurityContextHolder.getContext()
        .getAuthentication();
    return spPermissionEvaluator.hasPermission(
        authentication,
        adapterDescription.getCorrespondingDataStreamElementId(),
        permission);
  }

  static SuccessMessage operationResult(String title, List<String> warnings) {
    return warnings.isEmpty() ? Notifications.success(title)
        : new SuccessMessage(new Notification(title, "", String.join("\n", warnings)));
  }

  @PostMapping(path = "/{id}/stop", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<?> stopAdapter(@PathVariable("id") String elementId,
                                       @RequestParam(value = "forceStop", defaultValue = "false") boolean forceStop) {
    try {
      var adapter = getAdapterDescription(elementId);
      if (checkAdapterPermission(adapter, "WRITE")) {
        var warnings = managementService.stopAdapter(adapter, forceStop, getAuthenticatedUserSid());
        return ok(operationResult("Adapter stopped", warnings));
      } else {
        return unauthorized();
      }
    } catch (AdapterException e) {
      LOG.error("Could not stop adapter with id {}", elementId, e);
      return serverError(SpLogMessage.from(e));
    }
  }

  @PostMapping(path = "/{id}/start", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<?> startAdapter(@PathVariable("id") String elementId) {
    try {
      var adapterDescription = getAdapterDescription(elementId);
      if (checkAdapterPermission(adapterDescription, "WRITE")) {
        var warnings = managementService.startAdapter(adapterDescription, getAuthenticatedUserSid());
        return ok(operationResult("Adapter started", warnings));
      } else {
        return unauthorized();
      }
    } catch (AdapterException e) {
      LOG.error("Could not start adapter with id {}", elementId, e);
      return serverError(SpLogMessage.from(e));
    }
  }

  @DeleteMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasWriteAuthority()")
  public ResponseEntity<?> deleteAdapter(
      @PathVariable("id") String elementId,
      @RequestParam(value = "deleteAssociatedPipelines", defaultValue = "false") boolean deleteAssociatedPipelines) {
    try {
      var adapter = getAdapterDescription(elementId);
      if (checkAdapterPermission(adapter, "WRITE")) {
        var managed = managementService.outputs(adapter).stream().map(p -> p.getPipelineId()).toList();
        List<String> pipelinesUsingAdapter = getPipelinesUsingAdapter(elementId).stream()
            .filter(id -> !managed.contains(id)).toList();
        IPipelineStorage pipelineStorageAPI = resourceManager.managePipelines().getDb();

        if (pipelinesUsingAdapter.isEmpty()) {
          try {
            managementService.deleteAdapter(elementId);
            publishEvent(new DataStreamDeletedEvent(adapter.getCorrespondingDataStreamElementId()));
            publishEvent(new AdapterDeletedEvent(elementId));

            return ok(Notifications.success("Adapter with id: " + elementId + " is deleted."));
          } catch (AdapterException e) {
            LOG.error("Error while deleting adapter with id {}", elementId, e);
            return ok(Notifications.error(e.getMessage()));
          }
        } else if (!deleteAssociatedPipelines) {
          List<String> namesOfPipelinesUsingAdapter = pipelinesUsingAdapter
              .stream()
              .map(pipelineId -> pipelineStorageAPI.getElementById(
                      pipelineId)
                  .getName())
              .collect(Collectors.toList());
          return ResponseEntity.status(HttpStatus.SC_CONFLICT)
              .body(String.join(", ", namesOfPipelinesUsingAdapter));
        } else {
          // find out the names of pipelines that have an owner and the owner is not the
          // current user
          List<String> namesOfPipelinesNotOwnedByUser = pipelinesUsingAdapter
              .stream()
              .filter(pipelineId -> !permissionResourceManager.findForObjectId(
                      pipelineId)
                  .stream()
                  .findFirst()
                  .map(
                      Permission::getOwnerSid)
                  // if a pipeline has no owner, pretend the owner
                  // is the user so the user can delete it
                  .orElse(
                      this.getAuthenticatedUserSid())
                  .equals(
                      this.getAuthenticatedUserSid()))
              .map(pipelineId -> pipelineStorageAPI.getElementById(
                      pipelineId)
                  .getName())
              .collect(Collectors.toList());
          boolean isAdmin = SecurityContextHolder.getContext()
              .getAuthentication()
              .getAuthorities()
              .stream()
              .anyMatch(r -> r.getAuthority()
                  .equals(
                      DefaultRole.ROLE_ADMIN.name()));
          // if the user is admin or owns all pipelines using this adapter,
          // the user can delete all associated pipelines and this adapter
          if (isAdmin || namesOfPipelinesNotOwnedByUser.isEmpty()) {
            try {
              for (String pipelineId : pipelinesUsingAdapter) {
                pipelineManager.stopPipeline(pipelineId, false, requestManager);
                pipelineManager.deletePipeline(pipelineId);
                publishEvent(new PipelineDeletedEvent(pipelineId));
              }
              managementService.deleteAdapter(elementId);
              publishEvent(new DataStreamDeletedEvent(adapter.getCorrespondingDataStreamElementId()));
              publishEvent(new AdapterDeletedEvent(elementId));

              return ok(Notifications.success("Adapter with id: " + elementId
                  + " and all pipelines using the adapter are deleted."));
            } catch (Exception e) {
              LOG.error(
                  "Error while deleting adapter with id "
                      + elementId + " and all pipelines using the adapter",
                  e);
              return ok(Notifications.error(e.getMessage()));
            }
          } else {
            // otherwise, hint the user the names of pipelines using the adapter but not
            // owned by the user
            return ResponseEntity.status(HttpStatus.SC_CONFLICT)
                .body(String.join(", ", namesOfPipelinesNotOwnedByUser));
          }
        }
      } else {
        return unauthorized();
      }
    } catch (AdapterException e) {
      LOG.warn("Error while deleting adapter with id {}", elementId, e);
      return badRequest();
    }
  }

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority()")
  @PostFilter("hasPermission(filterObject.correspondingDataStreamElementId, 'READ')")
  public List<AdapterDescription> getAllAdapters() {
    return managementService.getAllAdapterInstances();
  }

  @GetMapping(path = "/summary", produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthority()")
  public ResourceSummaryDto<AdapterSummaryDto> getAdapterSummary() {
    return resourceManager.manageAdapters().getSummary(getAuthentication());
  }

  private AdapterDescription getAdapterDescription(String elementId) throws AdapterException {
    return managementService.getAdapter(elementId);
  }

  private CompactAdapter toCompactAdapterDescription(AdapterDescription adapterDescription) throws Exception {
    return new CompactAdapterManagement(List.of(), adapterDescriptionStorage).convertToCompactAdapter(adapterDescription);
  }

  private List<String> getPipelinesUsingAdapter(String adapterId) {
    return resourceManager.managePipelines().getDb()
        .getPipelinesUsingAdapter(adapterId);
  }

  private void publishEvent(Object event) {
    if (eventPublisher != null) {
      eventPublisher.publishEvent(event);
    }
  }

}
