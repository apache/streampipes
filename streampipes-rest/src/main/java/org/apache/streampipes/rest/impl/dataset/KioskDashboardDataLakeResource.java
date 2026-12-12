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

package org.apache.streampipes.rest.impl.dataset;

import org.apache.streampipes.dataexplorer.management.DatasetQueryService;
import org.apache.streampipes.dataexplorer.management.DatasetServices;
import org.apache.streampipes.dataexplorer.param.RestQuerySpecMapper;
import org.apache.streampipes.model.client.user.DefaultPrivilege;
import org.apache.streampipes.model.dataset.ChartDatasetReference;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.SpQueryResult;
import org.apache.streampipes.model.dataset.param.ProvidedRestQueryParams;
import org.apache.streampipes.model.monitoring.SpLogMessage;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.rest.core.base.impl.AbstractAuthGuardedRestResource;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDashboardStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.user.IPermissionStorage;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.apache.streampipes.model.dataset.param.SupportedRestQueryParams.QP_MISSING_VALUE_BEHAVIOUR;

@RestController
@RequestMapping("/api/v3/datalake/dashboard/kiosk")
public class KioskDashboardDataLakeResource extends AbstractAuthGuardedRestResource {

  private final DatasetQueryService queryService;
  private final IDashboardStorage dashboardStorage;
  private final IChartStorage dataExplorerWidgetStorage;
  private final IPermissionStorage permissionStorage;
  private final IDatasetMetadataStorage datasetStorage;

  public KioskDashboardDataLakeResource(IChartStorage dataExplorerWidgetStorage,
                                        SpResourceManager resourceManager, DatasetServices services) {
    this.dashboardStorage = resourceManager.manageDashboards().getDb();
    this.queryService = services.queries();
    this.dataExplorerWidgetStorage = dataExplorerWidgetStorage;
    this.permissionStorage = resourceManager.managePermissions().getDb();
    this.datasetStorage = resourceManager.manageDataLakeMeasures().getDb();
  }

  @PostMapping(path = "/{dashboardId}/data",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("this.hasReadAuthorityOrAnonymous(#dashboardId) and hasPermission(#dashboardId, 'READ')")
  public ResponseEntity<?> getData(@PathVariable("dashboardId") String dashboardId,
                                   @RequestBody List<KioskDashboardDataQuery> dataQueries) {
    var dashboard = dashboardStorage.getElementById(dashboardId);
    var dashboardWidgetIds = dashboard.getWidgets().stream()
        .map(w -> w.getDataViewElementId())
        .toList();

    if (dataQueries.stream().anyMatch(query -> !dashboardWidgetIds.contains(query.widgetId()))) {
      return badRequest("At least one widget was not found in dashboard");
    }

    try {
      var results = dataQueries.stream()
          .map(query -> executeKioskDataQuery(query.widgetId(), query.queryParams()))
          .toList();
      return ok(results);
    } catch (IllegalArgumentException e) {
      return badRequest(e.getMessage());
    } catch (RuntimeException e) {
      return badRequest(SpLogMessage.from(e));
    }
  }

  /**
   * The {@code measureName} query parameter is the element ID or the current name of the dataset. The query is only
   * executed if a source config of the widget references that dataset.
   */
  private SpQueryResult executeKioskDataQuery(String widgetId,
                                              Map<String, String> queryParams) {
    var widget = dataExplorerWidgetStorage.getElementById(widgetId);
    var identifier = queryParams.get("measureName");
    var dataset = resolveDataset(identifier);
    if (dataset == null || !referencesDataset(widget, dataset)) {
      throw new IllegalArgumentException("Measure name not found in widget configuration");
    }
    ProvidedRestQueryParams sanitizedParams = new ProvidedRestQueryParams(identifier, queryParams);
    var result = queryService.query(dataset, RestQuerySpecMapper.parse(sanitizedParams),
        RestQuerySpecMapper.options(sanitizedParams,
            "ignore".equals(sanitizedParams.getAsString(QP_MISSING_VALUE_BEHAVIOUR))));
    if (sanitizedParams.has("forId")) {
      result.setForId(sanitizedParams.getAsString("forId"));
    }
    return result;
  }

  private DatasetMetadata resolveDataset(String identifier) {
    if (identifier == null) {
      return null;
    }
    var dataset = datasetStorage.getElementById(identifier);
    return dataset != null ? dataset : datasetStorage.getByMeasureName(identifier);
  }

  private boolean referencesDataset(DataExplorerWidgetModel widget,
                                    DatasetMetadata dataset) {
    return ChartDatasetReference.sourceConfigs(widget)
        .stream()
        .anyMatch(sourceConfig -> ChartDatasetReference.references(
            sourceConfig, dataset, datasetId -> datasetStorage.getElementById(datasetId) != null));
  }

  public record KioskDashboardDataQuery(String widgetId,
                                       Map<String, String> queryParams) {

  }

  public boolean hasReadAuthorityOrAnonymous(String dashboardId) {
    return hasReadAuthority()
        || hasAnonymousAccessAuthority(dashboardId);
  }

  private boolean hasReadAuthority() {
    return isAdminOrHasAnyAuthority(DefaultPrivilege.Constants.PRIVILEGE_READ_DASHBOARD_VALUE);
  }

  private boolean hasAnonymousAccessAuthority(String dashboardId) {
    var perms = permissionStorage.getUserPermissionsForObject(dashboardId);
    return !perms.isEmpty() && perms.get(0).isReadAnonymous();
  }
}
