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

package org.apache.streampipes.export;

import org.apache.streampipes.model.ResourceMetadata;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.dashboard.DashboardModel;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.export.AdapterOverviewEntry;
import org.apache.streampipes.model.export.ChartOverviewEntry;
import org.apache.streampipes.model.export.DashboardOverviewEntry;
import org.apache.streampipes.model.export.OverviewExport;
import org.apache.streampipes.model.export.PipelineOverviewEntry;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.resource.management.SpResourceManager;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public class OverviewExportManager {

  public static OverviewExport getOverviewExport(SpResourceManager resourceManager) {
    return getOverviewExport(resourceManager, false);
  }

  public static OverviewExport getOverviewExport(SpResourceManager resourceManager,
                                                 boolean includeAdapterConfig) {
    var generatedAt = System.currentTimeMillis();
    var overview = new OverviewExport();
    overview.setGeneratedAt(generatedAt);
    overview.setGeneratedAtFormatted(formatTimestamp(generatedAt));
    overview.setAdapters(collectAdapters(resourceManager, includeAdapterConfig));
    overview.setPipelines(collectPipelines(resourceManager));
    overview.setDashboards(collectDashboards(resourceManager));
    overview.setCharts(collectCharts(resourceManager));
    return overview;
  }

  static String formatTimestamp(Long epochMs) {
    if (epochMs == null || epochMs <= 0L) {
      return null;
    }
    return DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(epochMs));
  }

  private static List<AdapterOverviewEntry> collectAdapters(SpResourceManager resourceManager,
                                                            boolean includeAdapterConfig) {
    return resourceManager.manageAdapters().getDb().findAll().stream()
        .map(adapter -> toAdapterEntry(resourceManager, adapter, includeAdapterConfig))
        .toList();
  }

  private static List<PipelineOverviewEntry> collectPipelines(SpResourceManager resourceManager) {
    return resourceManager.managePipelines().getDb().findAll().stream()
        .map(pipeline -> toPipelineEntry(resourceManager, pipeline))
        .toList();
  }

  private static List<DashboardOverviewEntry> collectDashboards(SpResourceManager resourceManager) {
    return resourceManager.manageDashboards().getDb().findAll().stream()
        .map(dashboard -> toDashboardEntry(resourceManager, dashboard))
        .toList();
  }

  private static List<ChartOverviewEntry> collectCharts(SpResourceManager resourceManager) {
    return resourceManager.manageCharts().getDb().findAll().stream()
        .map(chart -> toChartEntry(resourceManager, chart))
        .toList();
  }

  private static AdapterOverviewEntry toAdapterEntry(SpResourceManager resourceManager,
                                                     AdapterDescription adapter,
                                                     boolean includeAdapterConfig) {
    var createdAt = adapter.getCreatedAt() > 0L ? adapter.getCreatedAt() : null;
    var entry = new AdapterOverviewEntry();
    entry.setId(adapter.getElementId());
    entry.setName(adapter.getName());
    entry.setOwner(findAdapterOwner(resourceManager, adapter));
    entry.setCreatedAt(createdAt);
    entry.setCreatedAtFormatted(formatTimestamp(createdAt));
    entry.setAdapterType(adapter.getAppId());
    entry.setRunning(adapter.isRunning());
    if (includeAdapterConfig) {
      entry.setConfiguration(AdapterConfigExtractor.extract(adapter.getConfig()));
    }
    return entry;
  }

  private static PipelineOverviewEntry toPipelineEntry(SpResourceManager resourceManager,
                                                       Pipeline pipeline) {
    var createdAt = pipeline.getCreatedAt() > 0L ? pipeline.getCreatedAt() : null;
    var entry = new PipelineOverviewEntry();
    entry.setId(pipeline.getPipelineId());
    entry.setName(pipeline.getName());
    entry.setOwner(findOwner(resourceManager, pipeline.getPipelineId()));
    entry.setCreatedAt(createdAt);
    entry.setCreatedAtFormatted(formatTimestamp(createdAt));
    entry.setRunning(pipeline.isRunning());
    return entry;
  }

  private static DashboardOverviewEntry toDashboardEntry(SpResourceManager resourceManager,
                                                         DashboardModel dashboard) {
    var createdAt = getCreatedAt(dashboard.getMetadata());
    var entry = new DashboardOverviewEntry();
    entry.setId(dashboard.getElementId());
    entry.setName(dashboard.getName());
    entry.setOwner(findOwner(resourceManager, dashboard.getElementId()));
    entry.setCreatedAt(createdAt);
    entry.setCreatedAtFormatted(formatTimestamp(createdAt));
    entry.setWidgetCount(dashboard.getWidgets() == null ? 0 : dashboard.getWidgets().size());
    return entry;
  }

  private static ChartOverviewEntry toChartEntry(SpResourceManager resourceManager,
                                                 DataExplorerWidgetModel chart) {
    var createdAt = getCreatedAt(chart.getMetadata());
    var entry = new ChartOverviewEntry();
    entry.setId(chart.getElementId());
    entry.setName(extractWidgetTitle(chart));
    entry.setOwner(findOwner(resourceManager, chart.getElementId()));
    entry.setCreatedAt(createdAt);
    entry.setCreatedAtFormatted(formatTimestamp(createdAt));
    entry.setWidgetType(chart.getWidgetType());
    return entry;
  }

  private static String extractWidgetTitle(DataExplorerWidgetModel chart) {
    return Optional.ofNullable(chart.getBaseAppearanceConfig())
        .map(config -> config.get("widgetTitle"))
        .map(Object::toString)
        .filter(title -> !title.isBlank())
        .orElse(chart.getElementId());
  }

  private static Long getCreatedAt(ResourceMetadata metadata) {
    if (metadata == null) {
      return null;
    }
    long createdAt = metadata.getCreatedAtEpochMs();
    return createdAt > 0L ? createdAt : null;
  }

  private static String findAdapterOwner(SpResourceManager resourceManager,
                                         AdapterDescription adapter) {
    // adapter permissions are created on the adapter itself; older adapters may only have one on their stream
    var owner = findOwner(resourceManager, adapter.getElementId());
    if (owner == null && adapter.getCorrespondingDataStreamElementId() != null) {
      owner = findOwner(resourceManager, adapter.getCorrespondingDataStreamElementId());
    }
    return owner;
  }

  private static String findOwner(SpResourceManager resourceManager, String resourceId) {
    if (resourceId == null) {
      return null;
    }
    var permissions = resourceManager.managePermissions().findForObjectId(resourceId);
    if (permissions == null || permissions.isEmpty()) {
      return null;
    }
    var ownerSid = permissions.get(0).getOwnerSid();
    var principal = resourceManager.manageUsers().getPrincipalById(ownerSid);
    return principal != null ? principal.getUsername() : ownerSid;
  }
}
