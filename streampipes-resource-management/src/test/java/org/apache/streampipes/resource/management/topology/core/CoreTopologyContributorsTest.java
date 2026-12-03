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

package org.apache.streampipes.resource.management.topology.core;

import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.dashboard.DashboardItem;
import org.apache.streampipes.model.dashboard.DashboardModel;
import org.apache.streampipes.model.dataset.DataExplorerWidgetHealthStatus;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.topology.TopologyEdge;
import org.apache.streampipes.model.topology.TopologyNode;
import org.apache.streampipes.model.topology.TopologyNodeStatus;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;
import org.apache.streampipes.resource.management.DatasetSinks;
import org.apache.streampipes.resource.management.topology.TopologyStreamLink;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDashboardStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CoreTopologyContributorsTest {

  @Test
  void shouldContributeAdaptersWithStatus() {
    var storage = mock(IAdapterStorage.class);
    when(storage.findAll()).thenReturn(List.of(adapter("a1", "s1", true), adapter("a2", "s2", false)));

    var contribution = new AdapterTopologyContributor(storage).contribute();
    var nodes = contribution.nodes();

    assertEquals("adapter:a1", nodes.get(0).id());
    assertEquals(TopologyNodeStatus.RUNNING, nodes.get(0).status());
    assertEquals(TopologyNodeStatus.STOPPED, nodes.get(1).status());
    assertEquals("org.apache.streampipes.test.adapter", nodes.get(0).attributes().get("appId"));
    assertEquals(List.of(
        TopologyStreamLink.produces("s1", "adapter:a1"),
        TopologyStreamLink.produces("s2", "adapter:a2")
    ), contribution.streams());
  }

  @Test
  void shouldDeclareConsumedStreamsAndLinkDatasetsThroughMeasureNames() {
    var pipelines = mock(IPipelineStorage.class);
    var pipeline = pipeline("p1", true, PipelineHealthStatus.OK, List.of("s1", "unknown-stream"),
        List.of(datasetSink("plant/line?1"), datasetSink("plant/line?1"), otherSink()));
    when(pipelines.findAll()).thenReturn(List.of(pipeline));

    var contribution = new PipelineTopologyContributor(pipelines).contribute();

    assertEquals(List.of("pipeline:p1"), contribution.nodes().stream().map(TopologyNode::id).toList());
    assertEquals(List.of(TopologyEdge.of("pipeline:p1", "dataset:plant_line_1", "writes")), contribution.edges());
    assertEquals(List.of(
        TopologyStreamLink.consumes("s1", "pipeline:p1"),
        TopologyStreamLink.consumes("unknown-stream", "pipeline:p1")
    ), contribution.streams());
  }

  @Test
  void shouldMapPipelineHealthToStatus() {
    assertEquals(TopologyNodeStatus.STOPPED,
        PipelineTopologyContributor.status(pipeline("p", false, PipelineHealthStatus.FAILURE, List.of(), List.of())));
    assertEquals(TopologyNodeStatus.ERROR,
        PipelineTopologyContributor.status(pipeline("p", true, PipelineHealthStatus.FAILURE, List.of(), List.of())));
    assertEquals(TopologyNodeStatus.WARNING, PipelineTopologyContributor.status(
        pipeline("p", true, PipelineHealthStatus.REQUIRES_ATTENTION, List.of(), List.of())));
    assertEquals(TopologyNodeStatus.RUNNING,
        PipelineTopologyContributor.status(pipeline("p", true, PipelineHealthStatus.OK, List.of(), List.of())));
  }

  @Test
  void shouldKeyDatasetsByMeasureName() {
    var storage = mock(IDatasetMetadataStorage.class);
    var dataset = new DatasetMetadata();
    dataset.setElementId("dataset-element-id");
    dataset.setMeasureName("energy_15min");
    when(storage.findAll()).thenReturn(List.of(dataset));

    var node = new DatasetTopologyContributor(storage).contribute().nodes().get(0);

    assertEquals("dataset:energy_15min", node.id());
    assertEquals("dataset-element-id", node.elementId());
  }

  @Test
  void shouldLinkChartsToAllQueriedDatasets() {
    var storage = mock(IChartStorage.class);
    var chart = new DataExplorerWidgetModel();
    chart.setElementId("c1");
    chart.setWidgetType("line");
    chart.setBaseAppearanceConfig(new HashMap<>(Map.of("widgetTitle", "Oven temp")));
    chart.setHealthStatus(DataExplorerWidgetHealthStatus.REQUIRES_ATTENTION);
    var dataConfig = new HashMap<String, Object>();
    dataConfig.put("sourceConfigs", List.of(Map.of("measureName", "m1"), "invalid", Map.of("measureName", "m2"),
        Map.of("measureName", "m1")));
    chart.setDataConfig(dataConfig);
    var untitled = new DataExplorerWidgetModel();
    untitled.setElementId("c2");
    when(storage.findAll()).thenReturn(List.of(chart, untitled));

    var contribution = new ChartTopologyContributor(storage).contribute();

    assertEquals("Oven temp", contribution.nodes().get(0).label());
    assertEquals(TopologyNodeStatus.WARNING, contribution.nodes().get(0).status());
    assertEquals("c2", contribution.nodes().get(1).label());
    assertEquals(List.of(
        TopologyEdge.of("dataset:m1", "chart:c1", "queriedBy"),
        TopologyEdge.of("dataset:m2", "chart:c1", "queriedBy")
    ), contribution.edges());
  }

  @Test
  void shouldLinkDashboardsToChartsByDataViewElementId() {
    var storage = mock(IDashboardStorage.class);
    var dashboard = new DashboardModel();
    dashboard.setElementId("b1");
    dashboard.setName("Line 1");
    dashboard.setWidgets(List.of(item("tile-1", "c1"), item("tile-2", "c1"), item("tile-3", null)));
    when(storage.findAll()).thenReturn(List.of(dashboard));

    var contribution = new DashboardTopologyContributor(storage).contribute();

    assertEquals(List.of(TopologyEdge.of("chart:c1", "dashboard:b1", "shownIn")), contribution.edges());
  }

  @Test
  void shouldContributeSeparateInboundAndOutboundEndpointNodes() {
    var storage = mock(IEndpointResolutionStorage.class);
    var adapterResult = result(EndpointResolutionModelType.ADAPTER, "a1",
        ExternalEndpoint.inbound("tcp://broker:1883", "MQTT").withAttribute("topic", "Topic", "sensors/#"));
    var sinkResult = result(EndpointResolutionModelType.DATA_SINK, "p1",
        ExternalEndpoint.outbound("tcp://broker:1883", "MQTT").withAttribute("topic", "Topic", "alerts"));
    var otherAdapter = result(EndpointResolutionModelType.ADAPTER, "a2",
        ExternalEndpoint.inbound("tcp://broker:1883", "MQTT"));
    when(storage.findAll()).thenReturn(List.of(adapterResult, sinkResult, otherAdapter, result(
        EndpointResolutionModelType.ADAPTER, "a3")));

    var contribution = new EndpointTopologyContributor(storage).contribute();

    assertEquals(List.of("inbound-endpoint:tcp://broker:1883", "outbound-endpoint:tcp://broker:1883"),
        contribution.nodes().stream().map(TopologyNode::id).toList());
    assertEquals("MQTT", contribution.nodes().get(0).attributes().get("protocol"));
    var edges = contribution.edges();
    assertEquals(3, edges.size());
    assertEquals("inbound-endpoint:tcp://broker:1883", edges.get(0).source());
    assertEquals("adapter:a1", edges.get(0).target());
    assertEquals("feeds", edges.get(0).relation());
    assertEquals("sensors/#", edges.get(0).attributes().get(0).getValue());
    assertEquals("pipeline:p1", edges.get(1).source());
    assertEquals("publishesTo", edges.get(1).relation());
    assertEquals("adapter:a2", edges.get(2).target());
  }

  private AdapterDescription adapter(String id, String streamId, boolean running) {
    var adapter = new AdapterDescription();
    adapter.setElementId(id);
    adapter.setName(id);
    adapter.setAppId("org.apache.streampipes.test.adapter");
    adapter.setCorrespondingDataStreamElementId(streamId);
    adapter.setRunning(running);
    return adapter;
  }

  private Pipeline pipeline(String id, boolean running, PipelineHealthStatus health, List<String> streamIds,
                            List<DataSinkInvocation> sinks) {
    var pipeline = new Pipeline();
    pipeline.setElementId(id);
    pipeline.setName(id);
    pipeline.setRunning(running);
    pipeline.setHealthStatus(health);
    var streams = new ArrayList<SpDataStream>();
    for (var streamId : streamIds) {
      var stream = new SpDataStream();
      stream.setElementId(streamId);
      streams.add(stream);
    }
    pipeline.setStreams(streams);
    pipeline.setActions(new ArrayList<>(sinks));
    return pipeline;
  }

  private DataSinkInvocation datasetSink(String measureName) {
    var sink = new DataSinkInvocation();
    sink.setAppId(DatasetSinks.APP_ID);
    var measure = new FreeTextStaticProperty("db_measurement", "Measure", "");
    measure.setValue(measureName);
    sink.setStaticProperties(new ArrayList<>(List.of(measure)));
    return sink;
  }

  private DataSinkInvocation otherSink() {
    var sink = new DataSinkInvocation();
    sink.setAppId("org.apache.streampipes.sinks.brokers.jvm.mqtt");
    sink.setStaticProperties(new ArrayList<>());
    return sink;
  }

  private DashboardItem item(String id, String chartId) {
    var item = new DashboardItem();
    item.setId(id);
    item.setDataViewElementId(chartId);
    return item;
  }

  private EndpointResolutionResult result(EndpointResolutionModelType type, String resourceId,
                                          ExternalEndpoint... endpoints) {
    var result = new EndpointResolutionResult();
    result.setResourceType(type);
    result.setResourceId(resourceId);
    result.setEndpoints(new ArrayList<>(List.of(endpoints)));
    return result;
  }
}
