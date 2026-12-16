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
package org.apache.streampipes.connect.management.management;

import org.apache.streampipes.audit.api.AuditOutcome;
import org.apache.streampipes.audit.events.adapter.AdapterAuditRecorder;
import org.apache.streampipes.audit.events.adapter.AdapterCreationReason;
import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.commons.prometheus.adapter.AdapterMetrics;
import org.apache.streampipes.loadbalance.LoadManager;
import org.apache.streampipes.loadbalance.pipeline.ExtensionsLogProvider;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.execution.endpoint.ExtensionsServiceEndpointGenerator;
import org.apache.streampipes.manager.pipeline.ManagedOutputService;
import org.apache.streampipes.manager.pipeline.ManagedOutputs;
import org.apache.streampipes.manager.util.GroundingUtils;
import org.apache.streampipes.manager.verification.TypedElementVerifier;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.util.ElementIdGenerator;
import org.apache.streampipes.resource.management.AdapterResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;
import org.apache.streampipes.storage.api.system.IExtensionsServiceStorage;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * This class is responsible for managing all the adapter instances which are executed on worker
 * nodes
 */
public class AdapterMasterManagement {

  private static final Logger LOG = LoggerFactory.getLogger(AdapterMasterManagement.class);

  private final IExtensionsServiceStorage extensionsServiceStorage;
  private final AdapterMetrics adapterMetrics;

  private final WorkerRestClient workerRestClient;
  private final ExtensionServiceRequestManager requestManager;
  private final SpResourceManager resourceManager;
  private final AdapterResourceManager adapterResourceManager;
  private final AdapterAuditRecorder adapterAudit;
  private final ManagedOutputService managedOutputs;

  public AdapterMasterManagement(SpResourceManager resourceManager,
                                 AdapterMetrics adapterMetrics,
                                 WorkerRestClient workerRestClient,
                                 IExtensionsServiceStorage extensionsServiceStorage,
                                 ExtensionServiceRequestManager requestManager,
                                 AdapterAuditRecorder adapterAudit) {
    this.managedOutputs = new ManagedOutputService(resourceManager, requestManager);
    this.adapterAudit = Objects.requireNonNull(adapterAudit);
    this.extensionsServiceStorage = extensionsServiceStorage;
    this.adapterMetrics = adapterMetrics;
    this.resourceManager = resourceManager;
    this.adapterResourceManager = resourceManager.manageAdapters();
    this.workerRestClient = workerRestClient;
    this.requestManager = requestManager;
  }

  public void addAdapter(AdapterDescription adapterDescription,
                         String adapterId,
                         String principalSid)
      throws AdapterException {

    addAdapter(adapterDescription, adapterId, principalSid, List.of());
  }

  public void addAdapter(AdapterDescription adapterDescription, String adapterId, String principalSid,
                         List<DataSinkInvocation> sinks) throws AdapterException {
    boolean adapterPersisted = false;
    String streamId = null;
    boolean streamCreated;
    adapterDescription.setElementId(adapterId);
    try (var edit = ManagedOutputService.beginEdit(adapterDescription)) {
      streamId = ElementIdGenerator.makeElementId(SpDataStream.class);
      adapterDescription.setCreatedAt(System.currentTimeMillis());
      adapterDescription.setCorrespondingDataStreamElementId(streamId);
      adapterDescription.setEventGrounding(GroundingUtils.createEventGrounding());
      AdapterTransformationConfigDefaults.applyTo(adapterDescription);
      adapterDescription.setRunning(false);
      if (!sinks.isEmpty()) {
        var stream = new SourcesManagement().createAdapterDataStream(adapterDescription, streamId);
        var configured = managedOutputs.configure(adapterDescription.managingResource(), stream, sinks, List.of());
        managedOutputs.save(adapterDescription, List.of(), configured, principalSid,
            () -> adapterResourceManager.encryptAndCreate(adapterDescription));
      } else {
        adapterResourceManager.encryptAndCreate(adapterDescription);
      }
      adapterPersisted = true;

      streamCreated = createDataStreamForAdapter(adapterDescription, adapterId, streamId, principalSid);
    } catch (AdapterException | RuntimeException e) {
      adapterAudit.created(principalSid, adapterId, streamId,
          adapterPersisted ? AuditOutcome.PARTIAL : AuditOutcome.FAILED,
          adapterPersisted ? AdapterCreationReason.STREAM_CREATION_FAILED : AdapterCreationReason.ADAPTER_CREATION_FAILED);
      throw e;
    }
    adapterAudit.created(principalSid, adapterId, streamId,
        streamCreated ? AuditOutcome.SUCCEEDED : AuditOutcome.PARTIAL,
        streamCreated ? null : AdapterCreationReason.STREAM_CREATION_REJECTED);
  }

  public ManagedOutputs describeOutputs(AdapterDescription adapter, boolean editable) {
    var streamId = adapter.getCorrespondingDataStreamElementId();
    var target = new ManagedOutputs.Target("output", streamId, adapter.getName());
    return managedOutputs.describe(adapter, List.of(target), editable);
  }

  public boolean hasOutput(AdapterDescription adapter, String id) {
    return managedOutputs.hasOutput(adapter, id);
  }

  public List<Pipeline> outputs(AdapterDescription adapter) {
    return managedOutputs.resolve(adapter);
  }

  void updateOutputs(AdapterDescription adapter, List<Pipeline> configured, List<Pipeline> previous)
      throws AdapterException {
    var owner = configured.stream().anyMatch(p -> p.getRev() == null)
        ? resourceManager.managePermissions().findForObjectId(adapter.getCorrespondingDataStreamElementId())
            .stream().findFirst().orElseThrow().getOwnerSid() : null;
    managedOutputs.save(adapter, previous, configured, owner, () -> adapterResourceManager.encryptAndUpdate(adapter));
  }

  List<Pipeline> configureOutputs(AdapterDescription adapter, SpDataStream stream, List<Pipeline> previous,
                                  AdapterUpdateManagement.OutputUpdate update) {
    if (update != null && !managedOutputs.revision(adapter, previous).equals(update.revision())) {
      throw new StorageConflictException("The adapter outputs have changed since they were opened");
    }
    var sinks = update == null
        ? previous.stream().map(child -> child.getActions().getFirst()).toList()
        : update.sinks();
    return managedOutputs.configure(adapter.managingResource(), stream, sinks, previous);
  }

  boolean createDataStreamForAdapter(AdapterDescription adapterDescription, String adapterId,
                                          String streamId, String principalSid)
      throws AdapterException {
    var storedDescription =
        new SourcesManagement().createAdapterDataStream(adapterDescription, streamId);
    storedDescription.setCorrespondingAdapterId(adapterId);
    boolean success = installDataSource(storedDescription, principalSid);
    LOG.info("Install source (source URL: {} in backend", adapterDescription.getElementId());
    return success;
  }

  public AdapterDescription getAdapter(String elementId) throws AdapterException {
    AdapterDescription adapter = adapterResourceManager.getDb().getElementById(elementId);
    if (adapter == null) {
      throw new AdapterException("Adapter with ID " + elementId + " not found");
    }
    return adapter;
  }

  /**
   * First the adapter is stopped removed, then the corresponding data source is deleted
   *
   * @param elementId The elementId of the adapter instance
   * @throws AdapterException when adapter can not be stopped
   */
  public void deleteAdapter(String elementId) throws AdapterException {
    var stored = getAdapter(elementId);
    LoadManager.tryLockForAdapter();
    try (var edit = ManagedOutputService.beginEdit(stored)) {
      // Stop stream adapter
      try {
        stopDuringEdit(stored, true, null);
      } catch (AdapterException e) {
        if (!outputs(stored).isEmpty()) {
          throw e;
        }
        LOG.info("Could not stop adapter: " + elementId, e);
      }

      AdapterDescription adapter = adapterResourceManager.getDb().getElementById(elementId);
      // Delete adapter
      var children = outputs(adapter);
      managedOutputs.save(adapter, children, List.of(), null, () -> adapterResourceManager.delete(elementId));
      ExtensionsLogProvider.INSTANCE.remove(elementId);
      LOG.info("Successfully deleted adapter: " + elementId);

      // Delete data stream
      this.resourceManager.manageDataStreams().delete(adapter.getCorrespondingDataStreamElementId());
      LOG.info("Successfully deleted data stream: "
          + adapter.getCorrespondingDataStreamElementId());
    } finally {
      LoadManager.unLockForAdapter();
    }
  }

  public List<AdapterDescription> getAllAdapterInstances() {
    return adapterResourceManager.getDb().findAll();
  }

  public void stopAdapter(String elementId, boolean forceStop) throws AdapterException {
    stopAdapter(elementId, forceStop, null);
  }

  public void stopAdapter(String elementId, boolean forceStop, String actor) throws AdapterException {
    stopAdapter(getAdapter(elementId), forceStop, actor);
  }

  public void stopAdapter(AdapterDescription ad, boolean forceStop) throws AdapterException {
    stopAdapter(ad, forceStop, null);
  }

  public List<String> stopAdapter(AdapterDescription ad, boolean forceStop, String actor) throws AdapterException {
    try (var edit = ManagedOutputService.beginEdit(ad)) {
      return stopDuringEdit(ad, forceStop, actor);
    }
  }

  List<String> stopDuringEdit(AdapterDescription ad, boolean forceStop, String actor) throws AdapterException {
    boolean stopped = false;
    LoadManager.tryLockForAdapter();
    try {
      boolean wasRunning = ad.isRunning();
      boolean forced = wasRunning && stopWorker(ad, forceStop);
      stopped = true;
      var warnings = managedOutputs.stopOutputs(ad, forceStop);
      if (wasRunning) {
        ExtensionsLogProvider.INSTANCE.reset(ad.getElementId());

        // remove the adapter from the metrics manager so that
        // no metrics for this adapter are exposed anymore
        try {
          adapterMetrics.remove(ad.getElementId(), ad.getName());
        } catch (NoSuchElementException e) {
          LOG.error("Could not remove adapter metrics for adapter {}", ad.getName());
        }
      }
      adapterAudit.stopped(actor, ad.getElementId(),
          forced || !warnings.isEmpty() ? AuditOutcome.PARTIAL : AuditOutcome.SUCCEEDED, forceStop);
      return warnings;
    } catch (AdapterException | RuntimeException e) {
      if (!stopped && forceStop) {
        managedOutputs.forceStopAfterFailure(ad, e);
      }
      adapterAudit.stopped(actor, ad.getElementId(), stopped ? AuditOutcome.PARTIAL : AuditOutcome.FAILED, forceStop);
      throw e;
    } finally {
      LoadManager.unLockForAdapter();
    }
  }

  private boolean stopWorker(AdapterDescription ad, boolean forceStop) throws AdapterException {
    try {
      var service = extensionsServiceStorage.findAll().stream()
          .filter(svc -> {
            if (ad.getSelectedServiceId() != null) {
              return svc.getSvcId().equals(ad.getSelectedServiceId());
            } else {
              return svc.getServiceUrl().equals(ad.getSelectedEndpointUrl());
            }
          })
          .findFirst().orElseThrow(AdapterException::new);
      workerRestClient.stopAdapter(service, ad);
      return false;
    } catch (AdapterException e) {
      if (!forceStop) {
        throw new AdapterException("Could not stop adapter", e);
      }
      ad.setRunning(false);
      ad.setSelectedEndpointUrl(null);
      ad.setSelectedServiceId(null);
      adapterResourceManager.getDb().updateElement(ad);
      return true;
    }
  }

  public void startAdapter(String elementId) throws AdapterException {
    startAdapter(elementId, null);
  }

  public List<String> startAdapter(String elementId, String actor) throws AdapterException {
    return startAdapter(getAdapter(elementId), actor);
  }

  public void startAdapter(AdapterDescription ad) throws AdapterException {
    startAdapter(ad, null);
  }

  public List<String> startAdapter(AdapterDescription ad, String actor) throws AdapterException {
    try (var edit = ManagedOutputService.beginEdit(ad)) {
      return startDuringEdit(ad, actor);
    }
  }

  List<String> startDuringEdit(AdapterDescription ad, String actor) throws AdapterException {
    List<String> warnings;
    boolean started = false;
    LoadManager.tryLockForAdapter();
    try {
      try {
        // Find endpoint to start adapter on
        var service = new ExtensionsServiceEndpointGenerator(resourceManager.getServiceDiscovery())
            .selectService(ad.getAppId(), SpServiceUrlProvider.ADAPTER,
                                ad.getDeploymentConfiguration().getDesiredServiceTags());

        // Update selected endpoint URL of adapter
        ad.setSelectedEndpointUrl(service.getServiceUrl());
        ad.setSelectedServiceId(service.getSvcId());
        ad = adapterResourceManager.getDb().updateElement(ad);

        var stored = ad;
        try {
          warnings = managedOutputs.startProducer(stored, () -> {
            workerRestClient.invokeStreamAdapter(service, stored);
            return null;
          }).warnings();
        } catch (IllegalStateException failure) {
          throw new AdapterException(failure.getMessage(), failure);
        }
        started = true;

        // register the adapter at the metrics manager so that the AdapterHealthCheck
        // can send metrics
        adapterMetrics.register(ad.getElementId(), ad.getName());

        LOG.info("Started adapter " + ad.getElementId() + " on: " + ad.getSelectedServiceId());
      } catch (NoServiceEndpointsAvailableException e) {
        throw new AdapterException("Could not start adapter due to unavailable service endpoint",
            e);
      }
      adapterAudit.started(actor, ad.getElementId(), warnings.isEmpty() ? AuditOutcome.SUCCEEDED : AuditOutcome.PARTIAL);
      return warnings;
    } catch (AdapterException | RuntimeException e) {
      adapterAudit.started(actor, ad.getElementId(), started ? AuditOutcome.PARTIAL : AuditOutcome.FAILED);
      throw e;
    } finally {
      LoadManager.unLockForAdapter();
    }
  }

  private boolean installDataSource(SpDataStream stream, String principalSid) throws AdapterException {
    var storageApi = resourceManager.getPipelineElementDescriptionStorage();
    var verifier = new TypedElementVerifier<>(
        stream,
        storageApi,
        storageApi::exists,
        storageApi::storeDataStream,
        storageApi::update,
        SpServiceUrlProvider.DATA_STREAM,
        requestManager,
        resourceManager
    );
    // Adapter-created streams are local descriptions without a selected extension service.
    return verifier.verifyAndAdd(principalSid, false, null).isSuccess();
  }
}
