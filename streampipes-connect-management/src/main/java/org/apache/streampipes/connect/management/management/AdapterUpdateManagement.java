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
import org.apache.streampipes.audit.events.adapter.AdapterEditedDetails;
import org.apache.streampipes.commons.exceptions.connect.AdapterException;
import org.apache.streampipes.manager.pipeline.ManagedOutputService;
import org.apache.streampipes.manager.pipeline.update.DataStreamUpdateManagement;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.connect.adapter.PipelineUpdateInfo;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.resource.management.AdapterResourceManager;
import org.apache.streampipes.resource.management.DataStreamResourceManager;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.storage.api.exceptions.StorageConflictException;

import java.util.ArrayList;
import java.util.List;

public class AdapterUpdateManagement {

  private final AdapterAuditRecorder adapterAudit;
  private final AdapterEditChanges editChanges = new AdapterEditChanges();
  private final AdapterMasterManagement adapterMasterManagement;
  private final AdapterResourceManager adapterResourceManager;
  private final DataStreamResourceManager dataStreamResourceManager;
  private final DataStreamUpdateManagement dataStreamUpdateManagement;

  public AdapterUpdateManagement(AdapterMasterManagement adapterMasterManagement,
                                 SpResourceManager resourceManager,
                                 DataStreamUpdateManagement dataStreamUpdateManagement) {
    this.adapterAudit = new AdapterAuditRecorder(resourceManager.getAuditService());
    this.adapterMasterManagement = adapterMasterManagement;
    this.adapterResourceManager = resourceManager.manageAdapters();
    this.dataStreamResourceManager = resourceManager.manageDataStreams();
    this.dataStreamUpdateManagement = dataStreamUpdateManagement;
  }

  public void updateAdapter(AdapterDescription ad)
      throws AdapterException {
    updateAdapter(ad, null);
  }

  public List<String> updateAdapter(AdapterDescription ad, String actor) throws AdapterException {
    return updateAdapter(ad, actor, null);
  }

  public record OutputUpdate(String revision, List<DataSinkInvocation> sinks) {
  }

  public List<String> updateAdapter(AdapterDescription ad, String actor, OutputUpdate outputs)
      throws AdapterException {
    try (var edit = ManagedOutputService.beginEdit(ad)) {
      return updateWithOutputs(ad, actor, outputs);
    }
  }

  private List<String> updateWithOutputs(AdapterDescription ad, String actor, OutputUpdate outputs)
      throws AdapterException {
    var warnings = new ArrayList<String>();
    var id = ad.getElementId();
    var previous = adapterResourceManager.getDb().getElementById(id);
    if (ad.getRev() != null && !ad.getRev().equals(previous.getRev())) {
      throw new StorageConflictException("The adapter has changed since it was opened");
    }
    AdapterEditedDetails changes = editChanges.detect(previous, ad);
    boolean persisted = false;
    boolean stoppedForEdit = false;
    try {
      // update adapter in database
      AdapterTransformationConfigDefaults.applyTo(ad);
      var updatedDataStream = this.updateDataSource(ad);
      var children = adapterMasterManagement.outputs(previous);
      var configured = adapterMasterManagement.configureOutputs(previous, updatedDataStream, children, outputs);
      boolean shouldRestart = previous.isRunning();
      if (shouldRestart) {
        warnings.addAll(adapterMasterManagement.stopDuringEdit(previous, false, actor));
        stoppedForEdit = true;
        children = adapterMasterManagement.outputs(previous);
        ad.setRev(adapterMasterManagement.getAdapter(id).getRev());
      }
      ad.setRunning(false);
      if (!children.isEmpty() || !configured.isEmpty()) {
        adapterMasterManagement.updateOutputs(ad, configured, children);
      } else {
        this.adapterResourceManager.encryptAndUpdate(ad);
      }
      persisted = true;
      dataStreamUpdateManagement.updateDataStream(updatedDataStream);

      if (shouldRestart) {
        warnings.addAll(adapterMasterManagement.startDuringEdit(adapterMasterManagement.getAdapter(id), actor));
      }
    } catch (AdapterException | RuntimeException e) {
      persisted |= e instanceof ManagedOutputService.OutputCleanupException;
      if (stoppedForEdit && !persisted) {
        try {
          adapterMasterManagement.startDuringEdit(adapterMasterManagement.getAdapter(id), actor);
        } catch (AdapterException | RuntimeException restartFailure) {
          e.addSuppressed(restartFailure);
        }
      }
      adapterAudit.edited(actor, ad.getElementId(), persisted ? AuditOutcome.PARTIAL : AuditOutcome.FAILED, changes);
      throw e;
    }
    adapterAudit.edited(actor, ad.getElementId(), warnings.isEmpty() ? AuditOutcome.SUCCEEDED : AuditOutcome.PARTIAL,
        changes);
    return warnings;
  }

  public List<PipelineUpdateInfo> checkPipelineMigrations(AdapterDescription adapterDescription) {
    return dataStreamUpdateManagement.checkPipelineMigrations(toDataStreamUpdate(adapterDescription));
  }

  private SpDataStream updateDataSource(AdapterDescription ad) {
    // get data source
    SpDataStream dataStream = this.dataStreamResourceManager.find(ad.getCorrespondingDataStreamElementId());

    return SourcesManagement.updateDataStream(ad, new SpDataStream(dataStream));
  }

  private SpDataStream toDataStreamUpdate(AdapterDescription adapterDescription) {
    // create a new data stream because adapterDescription.getStream() misses the real id and name
    var dataStream = new SpDataStream();
    dataStream.setElementId(adapterDescription.getCorrespondingDataStreamElementId());
    dataStream.setName(adapterDescription.getName());
    dataStream.setEventSchema(adapterDescription.getEventSchema());
    return dataStream;
  }
}
