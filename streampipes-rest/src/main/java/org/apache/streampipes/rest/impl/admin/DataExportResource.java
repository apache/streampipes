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

package org.apache.streampipes.rest.impl.admin;

import org.apache.streampipes.audit.api.AuditOutcome;
import org.apache.streampipes.audit.events.settings.SettingsAuditRecorder;
import org.apache.streampipes.export.ExportManager;
import org.apache.streampipes.export.OverviewExportManager;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.pipeline.PipelineManager;
import org.apache.streampipes.model.export.ExportConfiguration;
import org.apache.streampipes.model.export.OverviewExport;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.rest.security.AuthConstants;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v2/export")
@PreAuthorize(AuthConstants.IS_ADMIN_ROLE)
public class DataExportResource extends AbstractAuthGuardedRestResource {

  private final ExtensionServiceRequestManager extensionServiceRequestManager;
  private final PipelineManager pipelineManager;
  private final SpResourceManager resourceManager;
  private final SettingsAuditRecorder audit;

  public DataExportResource(ExtensionServiceRequestManager extensionServiceRequestManager,
                            SpResourceManager resourceManager) {
    this.extensionServiceRequestManager = extensionServiceRequestManager;
    this.pipelineManager = new PipelineManager(resourceManager);
    this.resourceManager = resourceManager;
    this.audit = new SettingsAuditRecorder(resourceManager.getAuditService());

  }

  @Operation(
      summary = "Export a read-only overview of adapters, pipelines, charts, and dashboards (admin only)",
      description = "Returns resource metadata and ownership details. "
          + "When includeAdapterConfig is true, generic adapter configuration values are included "
          + "with secret properties redacted.",
      tags = {"Export"})
  @GetMapping(path = "/overview", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<OverviewExport> getOverview(
      @Parameter(description = "Include generic adapter configuration values (secrets are redacted)")
      @RequestParam(name = "includeAdapterConfig", defaultValue = "false") boolean includeAdapterConfig) {
    return ok(OverviewExportManager.getOverviewExport(resourceManager, includeAdapterConfig));
  }

  @PostMapping(
      path = "/preview",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<ExportConfiguration> getExportPreview(@RequestBody List<String> selectedAssetIds) {
    var exportConfig = ExportManager.getExportPreview(
        selectedAssetIds, extensionServiceRequestManager, resourceManager, pipelineManager);
    return ok(exportConfig);
  }

  @PostMapping(
      path = "/download",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
  public ResponseEntity<byte[]> download(@RequestBody ExportConfiguration exportConfiguration) throws IOException {
    var actor = getAuthenticatedUserSid();
    audit.exportDownloaded(actor, AuditOutcome.REQUESTED, exportConfiguration);
    try {
      var applicationPackage = ExportManager
          .getExportPackage(
              exportConfiguration,
              extensionServiceRequestManager,
              resourceManager,
              pipelineManager);
      audit.exportDownloaded(actor, AuditOutcome.SUCCEEDED, exportConfiguration);
      return ok(applicationPackage);
    } catch (IOException | RuntimeException e) {
      audit.exportDownloaded(actor, AuditOutcome.FAILED, exportConfiguration);
      throw e;
    }
  }

}
