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

package org.apache.streampipes.resource.management;

import org.apache.streampipes.model.client.user.DefaultRole;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.dataset.DatasetSummaryDto;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.user.IPermissionStorage;
import org.apache.streampipes.user.management.model.PrincipalUserDetails;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatasetMetadataResourceManagerTest {

  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);
  private final IPipelineStorage pipelineStorage = mock(IPipelineStorage.class);
  private DatasetMetadataResourceManager manager;

  @BeforeEach
  void setUp() {
    var permissionManager = mock(PermissionResourceManager.class);
    when(permissionManager.getDb()).thenReturn(mock(IPermissionStorage.class));
    manager = new DatasetMetadataResourceManager(datasetStorage, pipelineStorage, permissionManager);
    var dataset = dataset("dataset-id", "machine");
    when(datasetStorage.findAll()).thenReturn(List.of(dataset));
    when(datasetStorage.getElementById("dataset-id")).thenReturn(dataset);
    when(datasetStorage.getByMeasureName("machine")).thenReturn(dataset);
  }

  @Test
  void summaryListsPipelineBoundToTheDatasetEvenIfItsTextIsStale() {
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline("Bound", false, sink("old name", "dataset-id"))));

    var summary = summary();

    assertEquals(List.of("Bound"), summary.pipelines());
    assertTrue(summary.removable());
  }

  @Test
  void summaryListsUnboundPipelineWithExactlyTheDatasetName() {
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline("By name", true, sink("machine", null))));

    var summary = summary();

    assertEquals(List.of("By name"), summary.pipelines());
    assertFalse(summary.removable());
  }

  @Test
  void summaryIgnoresPipelinesOfOtherDatasets() {
    when(datasetStorage.getElementById("other-id")).thenReturn(dataset("other-id", "robot"));
    when(pipelineStorage.findAll()).thenReturn(List.of(
        pipeline("Bound to other", true, sink("machine", "other-id")),
        pipeline("Other name", true, sink("machine?", null))));

    var summary = summary();

    assertEquals(List.of(), summary.pipelines());
    assertTrue(summary.removable());
  }

  @Test
  void summaryContainsTheDescription() {
    datasetStorage.getElementById("dataset-id").setDescription("Sensor data of hall 3");
    when(pipelineStorage.findAll()).thenReturn(List.of());

    assertEquals("Sensor data of hall 3", summary().description());
  }

  private DatasetSummaryDto summary() {
    return manager.getSummary(admin()).resources().get(0);
  }

  private Authentication admin() {
    var principal = mock(PrincipalUserDetails.class);
    doReturn(List.of(new SimpleGrantedAuthority(DefaultRole.Constants.ROLE_ADMIN_VALUE)))
        .when(principal).getAuthorities();
    return new UsernamePasswordAuthenticationToken(principal, null);
  }

  private Pipeline pipeline(String name, boolean running, DataSinkInvocation sink) {
    var pipeline = new Pipeline();
    pipeline.setPipelineId(name);
    pipeline.setName(name);
    pipeline.setRunning(running);
    pipeline.setActions(List.of(sink));
    return pipeline;
  }

  private DataSinkInvocation sink(String name, String datasetId) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinkBinding.APP_ID);
    sink.setStaticProperties(List.of(
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_NAME_KEY, name),
        FreeTextStaticProperty.of(DatasetSinkBinding.DATASET_ID_KEY, datasetId)));
    return sink;
  }

  private DatasetMetadata dataset(String elementId, String name) {
    var dataset = new DatasetMetadata();
    dataset.setElementId(elementId);
    dataset.setMeasureName(name);
    return dataset;
  }
}
