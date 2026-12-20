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

package org.apache.streampipes.manager.endpoint;

import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.SecretStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResponse;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionStatus;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EndpointResolutionManagerTest {

  private static final String OPC_UA_APP_ID = "org.apache.streampipes.connect.iiot.adapters.opcua";
  private static final String MQTT_SINK_APP_ID = "org.apache.streampipes.sinks.brokers.jvm.mqtt";
  private static final String ENCRYPTED_PASSWORD = "encrypted:3f9a1c";

  private final SpServiceRegistration service = SpServiceRegistration.from(
      "ext", "group", "svc-1", "localhost", 8090, Set.of(), List.of(), "/health", Set.of());

  private InMemoryEndpointResolutionStorage resultStorage;
  private IAdapterStorage adapterStorage;
  private IPipelineStorage pipelineStorage;
  private EndpointResolutionClient client;
  private MutableClock clock;
  private boolean serviceAvailable;
  private EndpointResolutionManager manager;

  @BeforeEach
  void setUp() {
    resultStorage = new InMemoryEndpointResolutionStorage();
    adapterStorage = mock(IAdapterStorage.class);
    pipelineStorage = mock(IPipelineStorage.class);
    client = mock(EndpointResolutionClient.class);
    clock = new MutableClock(Instant.parse("2026-11-25T10:00:00Z"));
    serviceAvailable = true;
    manager = new EndpointResolutionManager(resultStorage, adapterStorage, pipelineStorage, this::selectService,
        client, clock);
    when(adapterStorage.findAll()).thenReturn(List.of());
    when(pipelineStorage.findAll()).thenReturn(List.of());
  }

  @Test
  void shouldStoreEndpointsAsReturnedAndSendConfigurationAsStored() throws Exception {
    var adapter = opcUaAdapter("adapter-1", "opc.tcp://10.0.4.12:4840", "1-a");
    when(adapterStorage.getElementById("adapter-1")).thenReturn(adapter);
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of(
        ExternalEndpoint.inbound("opc.tcp://plc-01:4840", "OPC UA").withAttribute("nodes", "Nodes", "12")
    )));

    manager.resolveAdapter("adapter-1", false);

    var result = resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1"));
    assertEquals(EndpointResolutionStatus.OK, result.getStatus());
    assertEquals(EndpointResolutionModelType.ADAPTER, result.getResourceType());
    assertEquals("adapter-1", result.getResourceId());
    assertEquals("1-a", result.getResourceRev());
    assertEquals(OPC_UA_APP_ID, result.getAppId());
    assertEquals(7, result.getVersion());
    assertEquals("opc.tcp://plc-01:4840", result.getEndpoints().get(0).getUri());
    assertEquals(clock.millis(), result.getResolvedAt());

    var request = ArgumentCaptor.forClass(EndpointResolutionRequest.class);
    verify(client).resolve(any(), request.capture());
    assertEquals(EndpointResolutionModelType.ADAPTER, request.getValue().getModelType());
    assertEquals(OPC_UA_APP_ID, request.getValue().getAppId());
    var sentSecret = (SecretStaticProperty) request.getValue().getStaticProperties().get(1);
    assertEquals(ENCRYPTED_PASSWORD, sentSecret.getValue());
    assertTrue(sentSecret.getEncrypted());
  }

  @Test
  void shouldSkipUnchangedRevisionUnlessForced() throws Exception {
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));

    manager.resolveAdapter("adapter-1", false);
    clock.advance(Duration.ofDays(30));
    manager.resolveAdapter("adapter-1", false);
    verify(client, times(1)).resolve(any(), any());

    manager.resolveAdapter("adapter-1", true);
    verify(client, times(2)).resolve(any(), any());
  }

  @Test
  void shouldResolveAgainWhenRevisionChanged() throws Exception {
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    manager.resolveAdapter("adapter-1", false);

    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://other-plc:4840", "2-b"));
    manager.resolveAdapter("adapter-1", false);

    verify(client, times(2)).resolve(any(), any());
    assertEquals("2-b",
        resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1")).getResourceRev());
  }

  @Test
  void shouldResolveAgainWhenConnectorVersionChanged() throws Exception {
    var adapter = opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a");
    when(adapterStorage.getElementById("adapter-1")).thenReturn(adapter);
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    manager.resolveAdapter("adapter-1", false);

    adapter.setVersion(8);
    manager.resolveAdapter("adapter-1", false);

    verify(client, times(2)).resolve(any(), any());
  }

  @Test
  void shouldStoreNoEndpointsWhenConnectorDoesNotSupportResolution() throws Exception {
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.unsupported());

    manager.resolveAdapter("adapter-1", false);
    manager.resolveAdapter("adapter-1", false);

    var result = resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1"));
    assertEquals(EndpointResolutionStatus.UNSUPPORTED, result.getStatus());
    assertTrue(result.getEndpoints().isEmpty());
    verify(client, times(1)).resolve(any(), any());
  }

  @Test
  void shouldKeepPreviousEndpointsWhenResolutionFails() throws Exception {
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of(
        ExternalEndpoint.inbound("opc.tcp://plc:4840", "OPC UA"))));
    manager.resolveAdapter("adapter-1", false);
    var firstResolvedAt = clock.millis();

    clock.advance(Duration.ofMinutes(5));
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4841", "2-b"));
    when(client.resolve(any(), any())).thenThrow(new IOException("connection refused"));
    manager.resolveAdapter("adapter-1", false);

    var result = resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1"));
    assertEquals(EndpointResolutionStatus.FAILED, result.getStatus());
    assertEquals("connection refused", result.getError());
    assertEquals("opc.tcp://plc:4840", result.getEndpoints().get(0).getUri());
    assertEquals(firstResolvedAt, result.getResolvedAt());
    assertEquals(clock.millis(), result.getCheckedAt());
  }

  @Test
  void shouldRetryFailedResolutionAndRecordMissingService() throws Exception {
    serviceAvailable = false;
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));

    manager.resolveAdapter("adapter-1", false);
    var failed = resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1"));
    assertEquals(EndpointResolutionStatus.FAILED, failed.getStatus());
    assertNull(failed.getResolvedAt());
    verify(client, never()).resolve(any(), any());

    serviceAvailable = true;
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    manager.resolveAdapter("adapter-1", false);

    assertEquals(EndpointResolutionStatus.OK,
        resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1")).getStatus());
  }

  @Test
  void shouldRemoveResultOfDeletedAdapter() throws Exception {
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    manager.resolveAdapter("adapter-1", false);

    when(adapterStorage.getElementById("adapter-1")).thenReturn(null);
    manager.resolveAdapter("adapter-1", false);

    assertTrue(resultStorage.documents.isEmpty());
  }

  @Test
  void shouldResolveSinksSkipDatasetSinkAndRemoveDroppedSinks() throws Exception {
    var pipeline = pipeline("pipeline-1",
        sink("mqtt-sink", MQTT_SINK_APP_ID),
        sink("dataset-sink", DatasetSinkBinding.APP_ID));
    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(pipeline);
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of(
        ExternalEndpoint.outbound("tcp://broker:1883", "MQTT").withAttribute("topic", "Topic", "alerts"))));

    manager.resolvePipelineSinks("pipeline-1", false);

    var key = EndpointResolutionResult.sinkKey("pipeline-1", "mqtt-sink");
    assertEquals(List.of(key), new ArrayList<>(resultStorage.documents.keySet()));
    var result = resultStorage.getElementById(key);
    assertEquals(EndpointResolutionModelType.DATA_SINK, result.getResourceType());
    assertEquals("mqtt-sink", result.getSinkElementId());
    assertEquals("tcp://broker:1883", result.getEndpoints().get(0).getUri());

    var request = ArgumentCaptor.forClass(EndpointResolutionRequest.class);
    verify(client).resolve(any(), request.capture());
    assertEquals(EndpointResolutionModelType.DATA_SINK, request.getValue().getModelType());

    pipeline.setActions(new ArrayList<>(List.of(sink("dataset-sink", DatasetSinkBinding.APP_ID))));
    manager.resolvePipelineSinks("pipeline-1", false);

    assertTrue(resultStorage.documents.isEmpty());
  }

  @Test
  void shouldRemoveSinkResultsOfDeletedPipeline() throws Exception {
    when(pipelineStorage.getElementById("pipeline-1"))
        .thenReturn(pipeline("pipeline-1", sink("mqtt-sink", MQTT_SINK_APP_ID)));
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    manager.resolvePipelineSinks("pipeline-1", false);

    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(null);
    manager.resolvePipelineSinks("pipeline-1", false);

    assertTrue(resultStorage.documents.isEmpty());
  }

  @Test
  void shouldResolveUnsupportedResultsAgainAndLeaveTheOthers() throws Exception {
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(adapterStorage.getElementById("adapter-2"))
        .thenReturn(opcUaAdapter("adapter-2", "opc.tcp://oven:4840", "1-a"));
    var pipeline = pipeline("pipeline-1", sink("mqtt-sink", MQTT_SINK_APP_ID));
    when(pipelineStorage.getElementById("pipeline-1")).thenReturn(pipeline);
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.unsupported());
    manager.resolveAdapter("adapter-1", false);
    manager.resolvePipelineSinks("pipeline-1", false);
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of(
        ExternalEndpoint.inbound("opc.tcp://oven:4840", "OPC UA"))));
    manager.resolveAdapter("adapter-2", false);
    var gone = new EndpointResolutionResult();
    gone.setElementId(EndpointResolutionResult.adapterKey("deleted-adapter"));
    gone.setResourceType(EndpointResolutionModelType.ADAPTER);
    gone.setResourceId("deleted-adapter");
    gone.setStatus(EndpointResolutionStatus.UNSUPPORTED);
    resultStorage.persist(gone);

    // a newer extensions service supports both connectors now
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of(
        ExternalEndpoint.inbound("opc.tcp://plc:4840", "OPC UA"))));
    var resolved = manager.resolveUnsupported();

    assertEquals(2, resolved);
    assertEquals(EndpointResolutionStatus.OK,
        resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-1")).getStatus());
    assertEquals(EndpointResolutionStatus.OK,
        resultStorage.getElementById(EndpointResolutionResult.sinkKey("pipeline-1", "mqtt-sink")).getStatus());
    assertEquals("opc.tcp://oven:4840", resultStorage.getElementById(EndpointResolutionResult.adapterKey("adapter-2"))
        .getEndpoints().get(0).getUri(), "a result that was resolved before is not asked again");
    assertFalse(resultStorage.documents.containsKey(EndpointResolutionResult.adapterKey("deleted-adapter")));
    verify(client, times(5)).resolve(any(), any());
  }

  @Test
  void shouldReconcileResolveNewAndRemoveOrphanedResults() throws Exception {
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    var adapter = opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a");
    when(adapterStorage.findAll()).thenReturn(List.of(adapter));
    when(pipelineStorage.findAll()).thenReturn(List.of(pipeline("pipeline-1", sink("mqtt-sink", MQTT_SINK_APP_ID))));
    var orphan = new EndpointResolutionResult();
    orphan.setElementId(EndpointResolutionResult.adapterKey("deleted-adapter"));
    resultStorage.persist(orphan);

    var first = manager.reconcile(false);
    var second = manager.reconcile(false);

    assertEquals(new EndpointResolutionManager.ReconciliationResult(2, 2, 1), first);
    assertEquals(new EndpointResolutionManager.ReconciliationResult(2, 0, 0), second);
    assertEquals(2, resultStorage.documents.size());
    assertFalse(resultStorage.documents.containsKey(EndpointResolutionResult.adapterKey("deleted-adapter")));
  }

  @Test
  void shouldRefreshAdapterOrPipelineById() throws Exception {
    when(client.resolve(any(), any())).thenReturn(EndpointResolutionResponse.of(List.of()));
    when(adapterStorage.getElementById("adapter-1"))
        .thenReturn(opcUaAdapter("adapter-1", "opc.tcp://plc:4840", "1-a"));
    when(pipelineStorage.getElementById("pipeline-1"))
        .thenReturn(pipeline("pipeline-1", sink("mqtt-sink", MQTT_SINK_APP_ID)));

    manager.refreshResource("adapter-1");
    manager.refreshResource("adapter-1");
    manager.refreshResource("pipeline-1");

    verify(client, times(3)).resolve(any(), any());
  }

  private SpServiceRegistration selectService(String appId,
                                              SpServiceUrlProvider provider,
                                              Set<SpServiceTag> customServiceTags)
      throws NoServiceEndpointsAvailableException {
    if (!serviceAvailable) {
      throw new NoServiceEndpointsAvailableException("no service for " + appId);
    }
    return service;
  }

  private AdapterDescription opcUaAdapter(String id, String serverUrl, String rev) {
    var adapter = new AdapterDescription();
    adapter.setElementId(id);
    adapter.setAppId(OPC_UA_APP_ID);
    adapter.setVersion(7);
    adapter.setRev(rev);
    var secret = new SecretStaticProperty("PASSWORD", "Password", "");
    secret.setValue(ENCRYPTED_PASSWORD);
    secret.setEncrypted(true);
    List<StaticProperty> config = new ArrayList<>(List.of(text("OPC_SERVER_URL", "Server URL", serverUrl), secret));
    adapter.setConfig(config);
    return adapter;
  }

  private Pipeline pipeline(String id, DataSinkInvocation... sinks) {
    var pipeline = new Pipeline();
    pipeline.setElementId(id);
    pipeline.setRev("1-p");
    pipeline.setActions(new ArrayList<>(List.of(sinks)));
    return pipeline;
  }

  private DataSinkInvocation sink(String elementId, String appId) {
    var sink = new DataSinkInvocation();
    sink.setElementId(elementId);
    sink.setAppId(appId);
    sink.setVersion(1);
    sink.setStaticProperties(new ArrayList<>(List.of(text("broker_url", "Broker URL", "tcp://broker"))));
    return sink;
  }

  private FreeTextStaticProperty text(String internalName, String label, String value) {
    var property = new FreeTextStaticProperty(internalName, label, "");
    property.setValue(value);
    return property;
  }

  private static class MutableClock extends Clock {

    private Instant now;

    MutableClock(Instant now) {
      this.now = now;
    }

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
