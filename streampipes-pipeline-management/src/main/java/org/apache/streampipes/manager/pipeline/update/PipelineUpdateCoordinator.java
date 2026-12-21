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

package org.apache.streampipes.manager.pipeline.update;

import org.apache.streampipes.commons.prometheus.pipelines.PipelinesStats;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.execution.PipelineExecutor;
import org.apache.streampipes.manager.matching.PipelineVerificationHandlerV2;
import org.apache.streampipes.manager.matching.output.OutputSchemaUnavailableException;
import org.apache.streampipes.manager.matching.v2.pipeline.MeasurementChangeValidationStep;
import org.apache.streampipes.manager.pipeline.PipelineElementUserCleaner;
import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.base.NamedStreamPipesEntity;
import org.apache.streampipes.model.connect.adapter.PipelineUpdateInfo;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.message.PipelineModificationMessage;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementValidationInfo;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

public class PipelineUpdateCoordinator {

  private static final Logger LOG = LoggerFactory.getLogger(PipelineUpdateCoordinator.class);
  private static final PipelinesStats PIPELINES_STATS = new PipelinesStats();
  private static final String DEFERRED_VALIDATION_NOTIFICATION_PREFIX = "Validation deferred: ";

  private final ExtensionServiceRequestManager requestManager;
  private final ChartSchemaUpdateCoordinator chartSchemaUpdateCoordinator;
  private final PipelineManager pipelineManager;
  private final SpResourceManager resourceManager;
  private final IPipelineStorage pipelineStorage;

  public PipelineUpdateCoordinator(ExtensionServiceRequestManager requestManager,
                                   SpResourceManager resourceManager) {
    this.requestManager = requestManager;
    this.resourceManager = resourceManager;
    this.chartSchemaUpdateCoordinator = new ChartSchemaUpdateCoordinator(
        resourceManager.manageCharts().getDb(), resourceManager.manageDataLakeMeasures().getDb());
    this.pipelineManager = new PipelineManager(resourceManager);
    this.pipelineStorage = resourceManager.managePipelines().getDb();
  }

  public void updatePipelines(SpDataStream dataStream) {
    updatePipelines(
        dataStream.getElementId(),
        dataStream.getName(),
        dataStream.getEventSchema(),
        "Data stream"
    );
  }

  public List<PipelineUpdateInfo> checkPipelineMigrations(SpDataStream dataStream) {
    return checkPipelineMigrations(
        dataStream.getElementId(),
        dataStream.getName(),
        dataStream.getEventSchema()
    );
  }

  private void updatePipelines(String affectedElementId,
                               String updatedStreamName,
                               EventSchema updatedEventSchema,
                               String notificationType) {
    // Producers rebuild their own sinks. Preflight still checks every affected pipeline.
    var affectedPipelines = pipelineManager.getPipelinesContainingElements(affectedElementId).stream()
        .filter(pipeline -> !pipeline.isManaged()).toList();

    affectedPipelines.forEach(pipeline -> {
      var shouldRestartPipeline = pipeline.isRunning();
      var pipelineStopped = new AtomicBoolean();
      var storedPipeline = pipelineManager.getPipeline(pipeline.getPipelineId());
      var updatedPipeline = updatePipeline(
          copyPipeline(storedPipeline), affectedElementId, updatedStreamName, updatedEventSchema);

      try {
        var verificationHandler = new PipelineVerificationHandlerV2(resourceManager.getServiceDiscovery(), updatedPipeline, requestManager);
        var modificationMessage = verificationHandler.verifyPipeline();
        var modifiedPipeline = verificationHandler.makeModifiedPipeline(modificationMessage).pipeline();
        removeDeferredValidationNotifications(modifiedPipeline);
        var canAutoMigrate = applyMigrationStatus(modifiedPipeline, modificationMessage, notificationType);
        if (!canAutoMigrate) {
          PIPELINES_STATS.updatePipelineHealthState(
              modifiedPipeline.getElementId(),
              modifiedPipeline.getName(),
              modifiedPipeline.getHealthStatus().toString()
          );
        }

        if (shouldRestartPipeline) {
          new PipelineExecutor(pipeline, requestManager, resourceManager).stopPipeline(true);
          pipelineStopped.set(true);
          modifiedPipeline.setRunning(false);
          modifiedPipeline.setRev(pipelineManager.getPipeline(pipeline.getPipelineId()).getRev());
        }
        PipelineElementUserCleaner.clearCorrespondingUsers(modifiedPipeline);
        pipelineStorage.updateElement(modifiedPipeline);

        if (shouldRestartPipeline && canAutoMigrate) {
          new PipelineExecutor(
              pipelineManager.getPipeline(pipeline.getPipelineId()), requestManager, resourceManager
          ).startPipeline();
        }
      } catch (OutputSchemaUnavailableException e) {
        try {
          deferPipelineUpdate(storedPipeline, notificationType, e);
        } catch (Exception notificationException) {
          LOG.warn("Could not record the deferred pipeline update for {}", storedPipeline.getName(), notificationException);
        }
        LOG.warn("Skipped pipeline update for {} because the output schema for {} is unavailable",
            storedPipeline.getName(), e.getAppId(), e);
      } catch (Exception e) {
        if (shouldRestartPipeline && !pipelineStopped.get()) {
          new PipelineExecutor(pipeline, requestManager, resourceManager).stopPipeline(true);
        }
        LOG.error("Could not update pipeline {}", updatedPipeline.getName(), e);
      }
    });
  }

  private List<PipelineUpdateInfo> checkPipelineMigrations(String affectedElementId,
                                                           String updatedStreamName,
                                                           EventSchema updatedEventSchema) {
    var affectedPipelines = pipelineManager.getPipelinesContainingElements(affectedElementId);
    var pipelineUpdateInfos = new ArrayList<PipelineUpdateInfo>();

    affectedPipelines.forEach(pipeline -> {
      var updatedPipeline = updatePipeline(
          copyPipeline(pipeline), affectedElementId, updatedStreamName, updatedEventSchema);
      try {
        var verificationHandler = new PipelineVerificationHandlerV2(resourceManager.getServiceDiscovery(), updatedPipeline, requestManager);
        var modificationMessage = verificationHandler.verifyPipeline();
        var updateInfo = makeUpdateInfo(modificationMessage, updatedPipeline);
        updateInfo.setChartSchemaUpdateInfos(
            chartSchemaUpdateCoordinator.checkChartMigrations(
                MeasurementUpdateUtils.resolveDatasets(
                    updatedPipeline, resourceManager.manageDataLakeMeasures().getDb()),
                updatedEventSchema));
        pipelineUpdateInfos.add(updateInfo);
      } catch (OutputSchemaUnavailableException e) {
        pipelineUpdateInfos.add(makeUnavailableUpdateInfo(pipeline, e));
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });

    return pipelineUpdateInfos;
  }

  private Pipeline copyPipeline(Pipeline pipeline) {
    var copy = pipeline.clone();
    copy.setRunning(pipeline.isRunning());
    copy.setRestartOnSystemReboot(pipeline.isRestartOnSystemReboot());
    copy.setStartedAt(pipeline.getStartedAt());
    copy.setPublicElement(pipeline.isPublicElement());
    copy.setLabels(new ArrayList<>(pipeline.getLabels()));
    copy.setLastMigratedAt(pipeline.getLastMigratedAt());
    copy.setPipelineNotifications(new ArrayList<>(pipeline.getPipelineNotifications()));
    copy.setStreams(pipeline.getStreams().stream().map(SpDataStream::new).toList());
    copy.setSepas(pipeline.getSepas().stream().map(this::copyProcessor).toList());
    copy.setActions(pipeline.getActions().stream().map(this::copySink).toList());
    return copy;
  }

  private DataProcessorInvocation copyProcessor(DataProcessorInvocation processor) {
    var copy = new DataProcessorInvocation(processor);
    copy.setSelectedServiceId(processor.getSelectedServiceId());
    return copy;
  }

  private DataSinkInvocation copySink(DataSinkInvocation sink) {
    var copy = new DataSinkInvocation(sink);
    copy.setSelectedServiceId(sink.getSelectedServiceId());
    return copy;
  }

  private PipelineUpdateInfo makeUnavailableUpdateInfo(Pipeline pipeline,
                                                       OutputSchemaUnavailableException exception) {
    var updateInfo = new PipelineUpdateInfo();
    updateInfo.setPipelineId(pipeline.getPipelineId());
    updateInfo.setPipelineName(pipeline.getName());
    updateInfo.setCanAutoMigrate(false);
    updateInfo.setValidationUnavailable(true);
    updateInfo.setMigrationInfo(exception.getMessage());
    return updateInfo;
  }

  private void deferPipelineUpdate(Pipeline pipeline,
                                   String notificationType,
                                   OutputSchemaUnavailableException exception) {
    var notification = deferredValidationNotification(notificationType, exception.getAppId());
    var notifications = new ArrayList<>(pipeline.getPipelineNotifications());
    if (notifications.contains(notification)) {
      return;
    }

    notifications.add(notification);
    pipeline.setPipelineNotifications(notifications);
    pipelineStorage.updateElement(pipeline);
  }

  private void removeDeferredValidationNotifications(Pipeline pipeline) {
    pipeline.setPipelineNotifications(pipeline.getPipelineNotifications().stream()
        .filter(notification -> !notification.startsWith(DEFERRED_VALIDATION_NOTIFICATION_PREFIX))
        .toList());
  }

  private String deferredValidationNotification(String notificationType,
                                                String appId) {
    return DEFERRED_VALIDATION_NOTIFICATION_PREFIX
        + "%s modification could not be validated because pipeline element %s is unavailable".formatted(
            notificationType, appId);
  }

  private Pipeline updatePipeline(Pipeline pipeline,
                                  String affectedElementId,
                                  String updatedStreamName,
                                  EventSchema updatedEventSchema) {
    var updatedStreams = pipeline
        .getStreams()
        .stream()
        .peek(stream -> {
          if (stream.getElementId().equals(affectedElementId)) {
            stream.setEventSchema(updatedEventSchema);
            stream.setName(updatedStreamName);
          }
        })
        .toList();

    pipeline.setStreams(updatedStreams);
    return pipeline;
  }

  public static boolean applyMigrationStatus(Pipeline pipeline, PipelineModificationMessage message, String type) {
    var info = makeUpdateInfo(message, pipeline);
    if (!info.isCanAutoMigrate()) {
      pipeline.setHealthStatus(requiresMeasurementUpdate(message)
          ? PipelineHealthStatus.HANDLE_MEASUREMENT_UPDATE : PipelineHealthStatus.REQUIRES_ATTENTION);
      pipeline.setPipelineNotifications(toNotification(info, type));
      pipeline.setValid(false);
    }
    return info.isCanAutoMigrate();
  }

  private static PipelineUpdateInfo makeUpdateInfo(PipelineModificationMessage modificationMessage,
                                                   Pipeline pipeline) {
    var updateInfo = new PipelineUpdateInfo();
    updateInfo.setPipelineId(pipeline.getPipelineId());
    updateInfo.setPipelineName(pipeline.getName());
    updateInfo.setCanAutoMigrate(canAutoMigrate(modificationMessage));
    updateInfo.setValidationInfos(extractModificationWarnings(pipeline, modificationMessage));
    return updateInfo;
  }

  private static boolean canAutoMigrate(PipelineModificationMessage modificationMessage) {
    return modificationMessage
        .getPipelineModifications()
        .stream()
        .allMatch(modification -> modification.isPipelineElementValid()
            && modification.getValidationInfos().isEmpty());
  }

  private static boolean requiresMeasurementUpdate(PipelineModificationMessage modificationMessage) {
    return modificationMessage
        .getPipelineModifications()
        .stream()
        .flatMap(modification -> modification.getValidationInfos().stream())
        .anyMatch(validationInfo -> validationInfo.getMessage() != null
            && validationInfo.getMessage().startsWith(MeasurementChangeValidationStep.MEASUREMENT_UPDATE_REQUIRED));
  }

  private static List<String> toNotification(PipelineUpdateInfo updateInfo,
                                             String updateType) {
    var notifications = new ArrayList<String>();
    updateInfo.getValidationInfos().forEach((pipelineElementName, validationInfos) -> {
      var message = validationInfos
          .stream()
          .map(PipelineElementValidationInfo::getMessage)
          .toList()
          .toString();
      notifications.add(String.format("%s modification: %s: %s", updateType, pipelineElementName, message));
    });
    return notifications;
  }

  private static Map<String, List<PipelineElementValidationInfo>> extractModificationWarnings(
      Pipeline pipeline,
      PipelineModificationMessage modificationMessage) {
    var infos = new HashMap<String, List<PipelineElementValidationInfo>>();
    modificationMessage
        .getPipelineModifications()
        .stream()
        .filter(modification -> !modification.getValidationInfos().isEmpty())
        .forEach(modification -> infos.put(
            getPipelineElementName(pipeline, modification.getElementId()),
            modification.getValidationInfos()
        ));

    return infos;
  }

  private static String getPipelineElementName(Pipeline pipeline,
                                               String elementId) {
    return Stream
        .concat(pipeline.getSepas().stream(), pipeline.getActions().stream())
        .filter(pipelineElement -> pipelineElement.getElementId().equals(elementId))
        .findFirst()
        .map(NamedStreamPipesEntity::getName)
        .orElse(elementId);
  }
}
