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

import org.apache.streampipes.audit.api.AuditService;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.execution.PipelineExecutor;
import org.apache.streampipes.manager.matching.PipelineVerificationHandlerV2;
import org.apache.streampipes.manager.matching.output.OutputSchemaUnavailableException;
import org.apache.streampipes.manager.matching.v2.pipeline.MeasurementChangeValidationStep;
import org.apache.streampipes.manager.pipeline.ManagedOutputService;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.connect.adapter.PipelineUpdateInfo;
import org.apache.streampipes.model.graph.DataProcessorInvocation;
import org.apache.streampipes.model.graph.DataSinkDescription;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.message.PipelineModificationMessage;
import org.apache.streampipes.model.pipeline.ManagingResource;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineElementValidationInfo;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.pipeline.PipelineModification;
import org.apache.streampipes.model.pipeline.PipelineModificationResult;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.resource.management.ChartResourceManager;
import org.apache.streampipes.resource.management.DatasetMetadataResourceManager;
import org.apache.streampipes.resource.management.PipelineResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineElementDescriptionStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.vocabulary.XSD;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PipelineUpdateCoordinatorTest {

  private static final String DATASET_SINK_APP_ID = "org.apache.streampipes.sinks.internal.jvm.dataset";

  @Test
  void updatePipelines_ShouldRestartRunningPipelinesForDataStreamUpdates() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    var affectedPipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Old stream");
    var storedPipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Old stream");
    var modifiedPipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Updated stream");

    var modificationMessage = new PipelineModificationMessage(List.of(validModification("sepa-1")));
    var verifiedPipelines = new ArrayList<Pipeline>();
    when(pipelineStorage.findAll()).thenReturn(List.of(affectedPipeline));
    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(storedPipeline, modifiedPipeline);

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) -> {
               verifiedPipelines.add((Pipeline) context.arguments().get(1));
               when(mock.verifyPipeline()).thenReturn(modificationMessage);
               when(mock.makeModifiedPipeline(modificationMessage))
                   .thenReturn(new PipelineModificationResult(modifiedPipeline, List.of()));
             });
         MockedConstruction<PipelineExecutor> executorConstruction =
             mockConstruction(PipelineExecutor.class)) {

      coordinator.updatePipelines(dataStream);

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      var updatedPipeline = verifiedPipelines.get(0);
      assertEquals("Updated stream", updatedPipeline.getStreams().get(0).getName());
      assertSame(dataStream.getEventSchema(), updatedPipeline.getStreams().get(0).getEventSchema());

      assertEquals(2, executorConstruction.constructed().size());
      verify(executorConstruction.constructed().get(0)).stopPipeline(true);
      verify(executorConstruction.constructed().get(1)).startPipeline();
      verify(pipelineStorage).updateElement(modifiedPipeline);
    }
  }

  @Test
  void updatePipelines_ShouldMarkPipelinesRequiringAttentionForDataStreamUpdates() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    var storedPipeline = makePipeline("pipeline-1", "Pipeline", false, "stream-1", "Old stream");
    var modifiedPipeline = makePipeline("pipeline-1", "Pipeline", false, "stream-1", "Updated stream");
    modifiedPipeline.setSepas(List.of(makeSepa("sepa-1", "Processor")));

    var warning = PipelineElementValidationInfo.error("Schema mismatch");
    var modificationMessage = new PipelineModificationMessage(List.of(invalidModification("sepa-1", warning)));
    var verifiedPipelines = new ArrayList<Pipeline>();
    when(pipelineStorage.findAll()).thenReturn(List.of(storedPipeline));
    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(storedPipeline);

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) -> {
               verifiedPipelines.add((Pipeline) context.arguments().get(1));
               when(mock.verifyPipeline()).thenReturn(modificationMessage);
               when(mock.makeModifiedPipeline(modificationMessage))
                   .thenReturn(new PipelineModificationResult(modifiedPipeline, List.of()));
             });
         MockedConstruction<PipelineExecutor> executorConstruction =
             mockConstruction(PipelineExecutor.class)) {

      coordinator.updatePipelines(dataStream);

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      var updatedPipeline = verifiedPipelines.get(0);
      assertEquals("Updated stream", updatedPipeline.getStreams().get(0).getName());
      assertSame(dataStream.getEventSchema(), updatedPipeline.getStreams().get(0).getEventSchema());

      assertEquals(0, executorConstruction.constructed().size());
      var pipelineCaptor = ArgumentCaptor.forClass(Pipeline.class);
      verify(pipelineStorage).updateElement(pipelineCaptor.capture());
      assertEquals(PipelineHealthStatus.REQUIRES_ATTENTION, pipelineCaptor.getValue().getHealthStatus());
      assertFalse(pipelineCaptor.getValue().isValid());
      assertEquals(List.of("Data stream modification: Processor: [Schema mismatch]"),
          pipelineCaptor.getValue().getPipelineNotifications());
    }
  }

  @Test
  void managedSinkUsesMeasurementMigrationStatusWhenItsSchemaChanges() {
    var resources = mock(SpResourceManager.class);
    var catalog = mock(IPipelineElementDescriptionStorage.class);
    when(resources.getPipelineElementDescriptionStorage()).thenReturn(catalog);
    var description = new DataSinkDescription();
    description.setAppId(DATASET_SINK_APP_ID);
    description.setName("Dataset");
    description.setSpDataStreams(List.of(new SpDataStream()));
    when(catalog.getDataSinkByAppId(DATASET_SINK_APP_ID)).thenReturn(description);
    var owner = new ManagingResource("adapter", "adapter-1");
    var previous = makePipeline("pipeline-1", "Pipeline", false, "stream-1", "Stream");
    var sink = makeDatasetSink();
    sink.setElementId("sink");
    previous.setManagedBy(owner);
    previous.setSepas(List.of());
    previous.setActions(List.of(sink));
    var stream = makeDataStream("stream-1", "Stream");
    stream.setEventSchema(makeSchema(makeMeasurementProperty("temperature", XSD.STRING)));
    var warning = PipelineElementValidationInfo.info(measurementUpdateRequiredMessage());
    var message = new PipelineModificationMessage(List.of(validModification("sink", warning)));
    message.setPipelineValid(true);
    try (var verification = mockConstruction(PipelineVerificationHandlerV2.class, (handler, context) -> {
      when(handler.verifyPipeline()).thenReturn(message);
      when(handler.makeModifiedPipeline(message))
          .thenReturn(new PipelineModificationResult((Pipeline) context.arguments().get(1), List.of()));
    })) {
      var service = new ManagedOutputService(resources, null);
      var migrated = service.configure(owner, stream, List.of(sink), List.of(previous)).getFirst();
      assertFalse(migrated.isValid());
      assertEquals(PipelineHealthStatus.HANDLE_MEASUREMENT_UPDATE, migrated.getHealthStatus());
      assertTrue(migrated.getPipelineNotifications().getFirst().contains(measurementUpdateRequiredMessage()));
    }
  }

  @Test
  void updatePipelines_ShouldMarkPipelineRequiringAttentionForCriticalMeasurementFieldChange() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    dataStream.setEventSchema(makeSchema(makeMeasurementProperty("temperature", XSD.STRING)));

    var storedPipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Old stream");
    storedPipeline.getStreams().get(0).setEventSchema(makeSchema(makeMeasurementProperty("temperature", XSD.INTEGER)));
    storedPipeline.setActions(List.of(makeDatasetSink()));

    var modifiedPipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Updated stream");
    var measurementUpdateInfo = PipelineElementValidationInfo.info(
        measurementUpdateRequiredMessage());
    var modificationMessage = new PipelineModificationMessage(List.of(validModification("sepa-1", measurementUpdateInfo)));
    when(pipelineStorage.findAll()).thenReturn(List.of(storedPipeline));
    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(storedPipeline);

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) -> {
               when(mock.verifyPipeline()).thenReturn(modificationMessage);
               when(mock.makeModifiedPipeline(modificationMessage))
                   .thenReturn(new PipelineModificationResult(modifiedPipeline, List.of()));
             });
         MockedConstruction<PipelineExecutor> executorConstruction =
             mockConstruction(PipelineExecutor.class)) {

      coordinator.updatePipelines(dataStream);

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      var pipelineCaptor = ArgumentCaptor.forClass(Pipeline.class);
      verify(pipelineStorage).updateElement(pipelineCaptor.capture());
      assertEquals(PipelineHealthStatus.HANDLE_MEASUREMENT_UPDATE, pipelineCaptor.getValue().getHealthStatus());
      assertFalse(pipelineCaptor.getValue().isValid());

      assertEquals(1, executorConstruction.constructed().size());
      verify(executorConstruction.constructed().get(0)).stopPipeline(true);
    }
  }

  @Test
  void updatePipelines_ShouldDeferPipelineUpdateWhenOutputSchemaIsUnavailable() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    var storedPipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Old stream");
    when(pipelineStorage.findAll()).thenReturn(List.of(storedPipeline));
    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(storedPipeline);

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) ->
                 when(mock.verifyPipeline()).thenThrow(new OutputSchemaUnavailableException("math-expression",
                     new RuntimeException("Service unavailable"))));
         MockedConstruction<PipelineExecutor> executorConstruction =
             mockConstruction(PipelineExecutor.class)) {

      coordinator.updatePipelines(dataStream);

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      assertEquals(0, executorConstruction.constructed().size());
      verify(pipelineStorage).updateElement(storedPipeline);
      assertTrue(storedPipeline.isRunning());
      assertTrue(storedPipeline.isValid());
      assertEquals("Old stream", storedPipeline.getStreams().getFirst().getName());
      assertEquals(List.of(
          "Validation deferred: Data stream modification could not be validated because pipeline element math-expression is unavailable"
      ), storedPipeline.getPipelineNotifications());
    }
  }

  @Test
  void preflightChecksManagedPipelinesWithUpdatedStreamButMigrationSkipsThem() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    var pipeline = makePipeline("pipeline-1", "Pipeline", false, "stream-1", "Old stream");
    pipeline.setManagedBy(new ManagingResource("adapter", "adapter-1"));
    var modificationMessage = new PipelineModificationMessage(List.of(validModification("sepa-1")));
    var verifiedPipelines = new ArrayList<Pipeline>();
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) -> {
               verifiedPipelines.add((Pipeline) context.arguments().get(1));
               when(mock.verifyPipeline()).thenReturn(modificationMessage);
               when(mock.makeModifiedPipeline(modificationMessage))
                   .thenReturn(new PipelineModificationResult((Pipeline) context.arguments().get(1), List.of()));
             })) {

      var result = coordinator.checkPipelineMigrations(dataStream);

      assertEquals(1, result.size());
      assertEquals("pipeline-1", result.get(0).getPipelineId());
      assertEquals("Pipeline", result.get(0).getPipelineName());
      assertTrue(result.get(0).isCanAutoMigrate());
      assertEquals(List.of(), result.get(0).getChartSchemaUpdateInfos());

      coordinator.updatePipelines(dataStream);
      assertEquals(1, verificationHandlerConstruction.constructed().size());
      var updatedPipeline = verifiedPipelines.get(0);
      assertEquals("Updated stream", updatedPipeline.getStreams().get(0).getName());
      assertSame(dataStream.getEventSchema(), updatedPipeline.getStreams().get(0).getEventSchema());
    }
  }

  @Test
  void checkPipelineMigrations_ShouldReportWarningsForDataStreamUpdates() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    var pipeline = makePipeline("pipeline-1", "Pipeline", false, "stream-1", "Old stream");
    pipeline.setSepas(List.of(makeSepa("sepa-1", "Processor")));
    var warning = PipelineElementValidationInfo.error("Schema mismatch");
    var modificationMessage = new PipelineModificationMessage(List.of(invalidModification("sepa-1", warning)));
    var verifiedPipelines = new ArrayList<Pipeline>();
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) -> {
               verifiedPipelines.add((Pipeline) context.arguments().get(1));
               when(mock.verifyPipeline()).thenReturn(modificationMessage);
               when(mock.makeModifiedPipeline(modificationMessage))
                   .thenReturn(new PipelineModificationResult((Pipeline) context.arguments().get(1), List.of()));
             })) {

      var result = coordinator.checkPipelineMigrations(dataStream);

      assertEquals(1, result.size());
      PipelineUpdateInfo updateInfo = result.get(0);
      assertFalse(updateInfo.isCanAutoMigrate());
      assertEquals(1, updateInfo.getValidationInfos().size());
      assertEquals(List.of(warning), updateInfo.getValidationInfos().get("Processor"));

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      var updatedPipeline = verifiedPipelines.get(0);
      assertEquals("Updated stream", updatedPipeline.getStreams().get(0).getName());
      assertSame(dataStream.getEventSchema(), updatedPipeline.getStreams().get(0).getEventSchema());
    }
  }

  @Test
  void checkPipelineMigrations_ShouldReportUnavailableOutputSchemaWithoutMutatingThePipeline() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    var pipeline = makePipeline("pipeline-1", "Pipeline", true, "stream-1", "Old stream");
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) ->
                 when(mock.verifyPipeline()).thenThrow(new OutputSchemaUnavailableException("math-expression",
                     new RuntimeException("Service unavailable"))))) {

      var result = coordinator.checkPipelineMigrations(dataStream);

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      assertEquals(1, result.size());
      assertTrue(result.getFirst().isValidationUnavailable());
      assertFalse(result.getFirst().isCanAutoMigrate());
      assertTrue(result.getFirst().getMigrationInfo().contains("math-expression"));
      assertEquals("Old stream", pipeline.getStreams().getFirst().getName());
    }
  }

  @Test
  void checkPipelineMigrations_ShouldDisableAutoMigrationForCriticalMeasurementFieldChange() {
    var requestManager = mock(ExtensionServiceRequestManager.class);
    var resourceManager = mock(SpResourceManager.class);
    var pipelineStorage = mock(IPipelineStorage.class);
    var coordinator = makeCoordinator(requestManager, resourceManager, pipelineStorage);
    var dataStream = makeDataStream("stream-1", "Updated stream");
    dataStream.setEventSchema(makeSchema(makeMeasurementProperty("temperature", XSD.STRING)));

    var pipeline = makePipeline("pipeline-1", "Pipeline", false, "stream-1", "Old stream");
    pipeline.getStreams().get(0).setEventSchema(makeSchema(makeMeasurementProperty("temperature", XSD.INTEGER)));
    pipeline.setActions(List.of(makeDatasetSink()));

    var measurementUpdateInfo = PipelineElementValidationInfo.info(
        measurementUpdateRequiredMessage());
    var modificationMessage = new PipelineModificationMessage(List.of(validModification("sepa-1", measurementUpdateInfo)));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline));

    try (MockedConstruction<PipelineVerificationHandlerV2> verificationHandlerConstruction =
             mockConstruction(PipelineVerificationHandlerV2.class, (mock, context) -> {
               when(mock.verifyPipeline()).thenReturn(modificationMessage);
               when(mock.makeModifiedPipeline(modificationMessage))
                   .thenReturn(new PipelineModificationResult((Pipeline) context.arguments().get(1), List.of()));
             })) {

      var result = coordinator.checkPipelineMigrations(dataStream);

      assertEquals(1, verificationHandlerConstruction.constructed().size());
      assertEquals(1, result.size());
      assertFalse(result.get(0).isCanAutoMigrate());
    }
  }

  private PipelineUpdateCoordinator makeCoordinator(ExtensionServiceRequestManager requestManager,
                                                    SpResourceManager resourceManager,
                                                    IPipelineStorage pipelineStorage) {
    var pipelineResourceManager = mock(PipelineResourceManager.class);
    var chartResourceManager = mock(ChartResourceManager.class);
    var chartStorage = mock(IChartStorage.class);
    when(resourceManager.managePipelines()).thenReturn(pipelineResourceManager);
    when(pipelineResourceManager.getDb()).thenReturn(pipelineStorage);
    when(resourceManager.manageCharts()).thenReturn(chartResourceManager);
    var datasetResourceManager = mock(DatasetMetadataResourceManager.class);
    when(resourceManager.manageDataLakeMeasures()).thenReturn(datasetResourceManager);
    when(datasetResourceManager.getDb()).thenReturn(mock(IDatasetMetadataStorage.class));
    when(chartResourceManager.getDb()).thenReturn(chartStorage);
    when(chartStorage.findAll()).thenReturn(List.of());
    when(resourceManager.getAuditService()).thenReturn(AuditService.disabled());
    return new PipelineUpdateCoordinator(requestManager, resourceManager);
  }

  private SpDataStream makeDataStream(String elementId, String name) {
    var dataStream = new SpDataStream();
    dataStream.setElementId(elementId);
    dataStream.setName(name);
    dataStream.setEventSchema(new EventSchema());
    return dataStream;
  }

  private Pipeline makePipeline(String pipelineId,
                                String name,
                                boolean running,
                                String streamElementId,
                                String streamName) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId(pipelineId);
    pipeline.setName(name);
    pipeline.setRunning(running);
    pipeline.setStreams(List.of(makeDataStream(streamElementId, streamName)));
    pipeline.setSepas(List.of(makeSepa("sepa-1", "Processor")));
    pipeline.setActions(List.of());
    return pipeline;
  }

  private DataSinkInvocation makeDatasetSink() {
    var sink = new DataSinkInvocation();
    sink.setAppId(DATASET_SINK_APP_ID);
    return sink;
  }

  private EventSchema makeSchema(EventPropertyPrimitive... eventProperties) {
    return new EventSchema(List.of(eventProperties));
  }

  private EventPropertyPrimitive makeMeasurementProperty(String runtimeName,
                                                        URI runtimeType) {
    var property = new EventPropertyPrimitive(runtimeType.toString(), runtimeName, "", "");
    property.setPropertyScope(PropertyScope.MEASUREMENT_PROPERTY.name());
    return property;
  }

  private String measurementUpdateRequiredMessage() {
    return MeasurementChangeValidationStep.MEASUREMENT_UPDATE_REQUIRED
        + ": temperature (" + XSD.INTEGER + " -> " + XSD.STRING + ")";
  }

  private DataProcessorInvocation makeSepa(String elementId, String name) {
    var sepa = new DataProcessorInvocation();
    sepa.setElementId(elementId);
    sepa.setName(name);
    return sepa;
  }

  private PipelineModification validModification(String elementId) {
    var modification = new PipelineModification();
    modification.setElementId(elementId);
    modification.setPipelineElementValid(true);
    return modification;
  }

  private PipelineModification validModification(String elementId,
                                                 PipelineElementValidationInfo validationInfo) {
    var modification = validModification(elementId);
    modification.setValidationInfos(List.of(validationInfo));
    return modification;
  }

  private PipelineModification invalidModification(String elementId,
                                                   PipelineElementValidationInfo validationInfo) {
    var modification = new PipelineModification();
    modification.setElementId(elementId);
    modification.setPipelineElementValid(false);
    modification.setValidationInfos(List.of(validationInfo));
    return modification;
  }
}
