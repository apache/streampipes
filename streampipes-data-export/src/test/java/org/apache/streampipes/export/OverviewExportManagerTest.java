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
import org.apache.streampipes.model.client.user.Permission;
import org.apache.streampipes.model.client.user.UserAccount;
import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.dashboard.DashboardItem;
import org.apache.streampipes.model.dashboard.DashboardModel;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.AnyStaticProperty;
import org.apache.streampipes.model.staticproperty.CodeInputStaticProperty;
import org.apache.streampipes.model.staticproperty.CollectionStaticProperty;
import org.apache.streampipes.model.staticproperty.ColorPickerStaticProperty;
import org.apache.streampipes.model.staticproperty.FileStaticProperty;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;
import org.apache.streampipes.model.staticproperty.MappingPropertyNary;
import org.apache.streampipes.model.staticproperty.MappingPropertyUnary;
import org.apache.streampipes.model.staticproperty.MatchingStaticProperty;
import org.apache.streampipes.model.staticproperty.OneOfStaticProperty;
import org.apache.streampipes.model.staticproperty.Option;
import org.apache.streampipes.model.staticproperty.RuntimeResolvableTreeInputStaticProperty;
import org.apache.streampipes.model.staticproperty.SecretStaticProperty;
import org.apache.streampipes.model.staticproperty.SlideToggleStaticProperty;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternative;
import org.apache.streampipes.model.staticproperty.StaticPropertyAlternatives;
import org.apache.streampipes.model.staticproperty.StaticPropertyGroup;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OverviewExportManagerTest {

  private static final long SAMPLE_TIMESTAMP = Instant.parse("2026-06-15T10:30:45Z").toEpochMilli();
  private static final String SAMPLE_FORMATTED = "2026-06-15T10:30:45Z";

  private SpResourceManager resourceManager;

  @BeforeEach
  void setUp() {
    resourceManager = mock(SpResourceManager.class, RETURNS_DEEP_STUBS);
    when(resourceManager.manageAdapters().getDb().findAll()).thenReturn(List.of());
    when(resourceManager.managePipelines().getDb().findAll()).thenReturn(List.of());
    when(resourceManager.manageDashboards().getDb().findAll()).thenReturn(List.of());
    when(resourceManager.manageCharts().getDb().findAll()).thenReturn(List.of());
    when(resourceManager.managePermissions().findForObjectId(anyString()))
        .thenReturn(List.of());
  }

  @Test
  void defaultOverviewOmitsAdapterConfigAndFormatsTimestamps() {
    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-1");
    adapter.setName("Simulator");
    adapter.setAppId("org.apache.streampipes.connect.iiot.adapters.simulator.machine");
    adapter.setRunning(true);
    adapter.setCreatedAt(SAMPLE_TIMESTAMP);
    adapter.setCorrespondingDataStreamElementId("stream-1");
    adapter.setConfig(List.of(FreeTextStaticProperty.of("wait-time-ms", "1000")));

    var pipeline = new Pipeline();
    pipeline.setPipelineId("pipeline-1");
    pipeline.setName("Demo Pipeline");
    pipeline.setRunning(false);
    pipeline.setCreatedAt(0L);

    var metadata = new ResourceMetadata();
    metadata.setCreatedAtEpochMs(SAMPLE_TIMESTAMP);

    var dashboard = mock(DashboardModel.class);
    when(dashboard.getElementId()).thenReturn("dashboard-1");
    when(dashboard.getName()).thenReturn("Main Dashboard");
    when(dashboard.getMetadata()).thenReturn(metadata);
    when(dashboard.getWidgets()).thenReturn(List.of(new DashboardItem(), new DashboardItem()));

    var chart = mock(DataExplorerWidgetModel.class);
    when(chart.getElementId()).thenReturn("chart-1");
    when(chart.getWidgetType()).thenReturn("table");
    when(chart.getMetadata()).thenReturn(metadata);
    when(chart.getBaseAppearanceConfig()).thenReturn(Map.of("widgetTitle", "Machine Table"));

    var adminUser = new UserAccount();
    adminUser.setUsername("admin@streampipes.apache.org");

    var streamPermission = new Permission();
    streamPermission.setOwnerSid("admin-sid");

    var dashboardPermission = new Permission();
    dashboardPermission.setOwnerSid("unknown-sid");

    when(resourceManager.manageAdapters().getDb().findAll()).thenReturn(List.of(adapter));
    when(resourceManager.managePipelines().getDb().findAll()).thenReturn(List.of(pipeline));
    when(resourceManager.manageDashboards().getDb().findAll()).thenReturn(List.of(dashboard));
    when(resourceManager.manageCharts().getDb().findAll()).thenReturn(List.of(chart));
    when(resourceManager.managePermissions().findForObjectId("stream-1")).thenReturn(List.of(streamPermission));
    when(resourceManager.managePermissions().findForObjectId("dashboard-1")).thenReturn(List.of(dashboardPermission));
    when(resourceManager.manageUsers().getPrincipalById("admin-sid")).thenReturn(adminUser);
    when(resourceManager.manageUsers().getPrincipalById("unknown-sid")).thenReturn(null);

    var overview = OverviewExportManager.getOverviewExport(resourceManager);

    assertTrue(overview.getGeneratedAt() > 0L);
    assertEquals(Instant.ofEpochMilli(overview.getGeneratedAt()).toString(), overview.getGeneratedAtFormatted());

    assertEquals(1, overview.getAdapters().size());
    var adapterEntry = overview.getAdapters().get(0);
    assertEquals("adapter-1", adapterEntry.getId());
    assertEquals("Simulator", adapterEntry.getName());
    assertEquals("admin@streampipes.apache.org", adapterEntry.getOwner());
    assertEquals(SAMPLE_TIMESTAMP, adapterEntry.getCreatedAt());
    assertEquals(SAMPLE_FORMATTED, adapterEntry.getCreatedAtFormatted());
    assertTrue(adapterEntry.isRunning());
    assertNull(adapterEntry.getConfiguration());

    assertEquals(1, overview.getPipelines().size());
    var pipelineEntry = overview.getPipelines().get(0);
    assertEquals("pipeline-1", pipelineEntry.getId());
    assertFalse(pipelineEntry.isRunning());
    assertNull(pipelineEntry.getCreatedAt());
    assertNull(pipelineEntry.getCreatedAtFormatted());

    assertEquals(1, overview.getDashboards().size());
    var dashboardEntry = overview.getDashboards().get(0);
    assertEquals("unknown-sid", dashboardEntry.getOwner());
    assertEquals(2, dashboardEntry.getWidgetCount());
    assertEquals(SAMPLE_FORMATTED, dashboardEntry.getCreatedAtFormatted());

    assertEquals(1, overview.getCharts().size());
    var chartEntry = overview.getCharts().get(0);
    assertEquals("Machine Table", chartEntry.getName());
    assertEquals("table", chartEntry.getWidgetType());
    assertEquals(SAMPLE_FORMATTED, chartEntry.getCreatedAtFormatted());
  }

  @Test
  void includeAdapterConfigExtractsAllSupportedPropertiesAndRedactsSecrets() {
    var oneOf = new OneOfStaticProperty("mode", "Mode", "");
    var selectedOption = new Option("SignAndEncrypt", "SIGN_AND_ENCRYPT");
    selectedOption.setSelected(true);
    oneOf.setOptions(List.of(new Option("None", "NONE"), selectedOption));

    var anyOf = new AnyStaticProperty("features", "Features", "");
    var featA = new Option("Feature A", "feat-a");
    featA.setSelected(true);
    var featB = new Option("Feature B", "feat-b");
    featB.setSelected(false);
    var featC = new Option("Feature C", "feat-c");
    featC.setSelected(true);
    anyOf.setOptions(List.of(featA, featB, featC));

    var secret = new SecretStaticProperty("password", "Password", "");
    secret.setValue("super-secret-value");

    var emptySecret = new SecretStaticProperty("empty-secret", "Empty Secret", "");
    emptySecret.setValue("");

    var toggle = new SlideToggleStaticProperty("auto-reconnect", "Auto reconnect", "", false);
    toggle.setSelected(true);

    var code = new CodeInputStaticProperty("script", "Script", "");
    code.setValue("return event;");

    var color = new ColorPickerStaticProperty("color", "Color", "");
    color.setSelectedColor("#123456");

    var file = new FileStaticProperty("cert-file", "Certificate", "");
    file.setLocationPath("/tmp/cert.pem");

    var mappingUnary = new MappingPropertyUnary("timestamp-field", "Timestamp", "");
    mappingUnary.setSelectedProperty("s0::timestamp");

    var mappingNary = new MappingPropertyNary("measure-fields", "Measures", "");
    mappingNary.setSelectedProperties(List.of("s0::temp", "s0::pressure"));

    var tree = new RuntimeResolvableTreeInputStaticProperty("nodes", "Nodes", "");
    tree.setSelectedNodesInternalNames(List.of("ns=2;s=Temp"));

    var group = new StaticPropertyGroup(
        "nested-group",
        "Group",
        "",
        List.of(FreeTextStaticProperty.of("host", "localhost")));

    var selectedAlt = new StaticPropertyAlternative("oauth", "OAuth", "");
    selectedAlt.setSelected(true);
    selectedAlt.setStaticProperty(FreeTextStaticProperty.of("issuer", "https://auth.example.com"));
    var unselectedAlt = new StaticPropertyAlternative("anonymous", "Anonymous", "");
    unselectedAlt.setSelected(false);
    var alternatives = new StaticPropertyAlternatives("auth", "Auth", "");
    alternatives.setAlternatives(List.of(unselectedAlt, selectedAlt));

    var collection = new CollectionStaticProperty(
        "tags",
        "Tags",
        "",
        List.of(FreeTextStaticProperty.of("tag", "alpha"), FreeTextStaticProperty.of("tag", "beta")),
        "String");

    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-2");
    adapter.setName("Generic Adapter");
    adapter.setCreatedAt(SAMPLE_TIMESTAMP);
    adapter.setConfig(List.of(
        FreeTextStaticProperty.of("wait-time-ms", "500"),
        oneOf,
        anyOf,
        secret,
        emptySecret,
        toggle,
        code,
        color,
        file,
        mappingUnary,
        mappingNary,
        tree,
        group,
        alternatives,
        collection));

    when(resourceManager.manageAdapters().getDb().findAll()).thenReturn(List.of(adapter));

    var overview = OverviewExportManager.getOverviewExport(resourceManager, true);
    var config = overview.getAdapters().get(0).getConfiguration();

    assertNotNull(config);
    assertEquals("500", config.get("wait-time-ms"));
    assertEquals("SIGN_AND_ENCRYPT", config.get("mode"));
    assertEquals(List.of("feat-a", "feat-c"), config.get("features"));
    assertEquals(AdapterConfigExtractor.REDACTED_VALUE, config.get("password"));
    assertFalse(config.containsKey("empty-secret"));
    assertEquals(Boolean.TRUE, config.get("auto-reconnect"));
    assertEquals("return event;", config.get("script"));
    assertEquals("#123456", config.get("color"));
    assertEquals("/tmp/cert.pem", config.get("cert-file"));
    assertEquals("s0::timestamp", config.get("timestamp-field"));
    assertEquals(List.of("s0::temp", "s0::pressure"), config.get("measure-fields"));
    assertEquals(List.of("ns=2;s=Temp"), config.get("nodes"));
    assertEquals(Map.of("host", "localhost"), config.get("nested-group"));
    assertEquals(Map.of("oauth", Map.of("issuer", "https://auth.example.com")), config.get("auth"));
    assertEquals(List.of("alpha", "beta"), config.get("tags"));
  }

  @Test
  void defaultOverviewSerializationOmitsConfigurationAndHandlesEdgeCases() throws Exception {
    var adapter = new AdapterDescription();
    adapter.setElementId(null);
    adapter.setName("Adapter Without Id");
    adapter.setCreatedAt(SAMPLE_TIMESTAMP);
    adapter.setConfig(List.of(FreeTextStaticProperty.of("wait-time-ms", "1000")));

    var chart = mock(DataExplorerWidgetModel.class);
    when(chart.getElementId()).thenReturn("chart-blank-title");
    when(chart.getWidgetType()).thenReturn("table");
    when(chart.getBaseAppearanceConfig()).thenReturn(Map.of("widgetTitle", "   "));

    var dashboard = mock(DashboardModel.class);
    when(dashboard.getElementId()).thenReturn("dashboard-null-perms");
    when(dashboard.getName()).thenReturn("Dashboard Null Perms");

    when(resourceManager.manageAdapters().getDb().findAll()).thenReturn(List.of(adapter));
    when(resourceManager.manageCharts().getDb().findAll()).thenReturn(List.of(chart));
    when(resourceManager.manageDashboards().getDb().findAll()).thenReturn(List.of(dashboard));
    when(resourceManager.managePermissions().findForObjectId("dashboard-null-perms")).thenReturn(null);

    var overview = OverviewExportManager.getOverviewExport(resourceManager, false);

    assertNull(overview.getAdapters().get(0).getOwner());
    assertNull(overview.getDashboards().get(0).getOwner());
    assertEquals("chart-blank-title", overview.getCharts().get(0).getName());

    var json = JacksonSerializer.getObjectMapper().writeValueAsString(overview);
    var root = JacksonSerializer.getObjectMapper().readTree(json);
    var adapterNode = root.get("adapters").get(0);
    assertFalse(adapterNode.has("configuration"));
    assertTrue(root.has("generatedAt"));
    assertTrue(root.has("generatedAtFormatted"));
  }

  @Test
  void handlesNullAndEmptyAdapterConfig() {
    var nullConfigAdapter = new AdapterDescription();
    nullConfigAdapter.setElementId("adapter-null");
    nullConfigAdapter.setName("Null Config");
    nullConfigAdapter.setConfig(null);

    var emptyConfigAdapter = new AdapterDescription();
    emptyConfigAdapter.setElementId("adapter-empty");
    emptyConfigAdapter.setName("Empty Config");
    emptyConfigAdapter.setConfig(List.of());

    when(resourceManager.manageAdapters().getDb().findAll())
        .thenReturn(List.of(nullConfigAdapter, emptyConfigAdapter));

    var withoutConfig = OverviewExportManager.getOverviewExport(resourceManager, false);
    assertNull(withoutConfig.getAdapters().get(0).getConfiguration());
    assertNull(withoutConfig.getAdapters().get(1).getConfiguration());

    var withConfig = OverviewExportManager.getOverviewExport(resourceManager, true);
    assertEquals(Map.of(), withConfig.getAdapters().get(0).getConfiguration());
    assertEquals(Map.of(), withConfig.getAdapters().get(1).getConfiguration());
  }

  @Test
  void extractsDeeplyNestedPropertiesRedactsSecretsAndPreservesSpecialCharacters() {
    var nestedSecret = new SecretStaticProperty("api-token", "API Token", "");
    nestedSecret.setValue("nested-secret-token");
    var specialValue = "line1\n\"quoted\"\\path — Café 日本語";
    var specialText = FreeTextStaticProperty.of("notes", specialValue);

    var innerGroup = new StaticPropertyGroup(
        "credentials",
        "Credentials",
        "",
        List.of(nestedSecret, specialText));

    var alt = new StaticPropertyAlternative("token-auth", "Token Auth", "");
    alt.setSelected(true);
    alt.setStaticProperty(innerGroup);

    var alternatives = new StaticPropertyAlternatives("auth-method", "Auth Method", "");
    alternatives.setAlternatives(List.of(alt));

    var outerGroup = new StaticPropertyGroup("security", "Security", "", List.of(alternatives));

    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-nested");
    adapter.setName("Nested Adapter");
    adapter.setConfig(List.of(outerGroup));

    when(resourceManager.manageAdapters().getDb().findAll()).thenReturn(List.of(adapter));

    var overview = OverviewExportManager.getOverviewExport(resourceManager, true);
    var config = overview.getAdapters().get(0).getConfiguration();

    assertEquals(
        Map.of(
            "auth-method",
            Map.of(
                "token-auth",
                Map.of(
                    "credentials",
                    Map.of(
                        "api-token", AdapterConfigExtractor.REDACTED_VALUE,
                        "notes", specialValue)))),
        config.get("security"));
  }

  @Test
  void extractsMatchingStaticPropertyAndAlternativeWithoutNestedProperty() {
    var matching = new MatchingStaticProperty(
        "match",
        "Match",
        "",
        URI.create("https://example.org/left"),
        URI.create("https://example.org/right"));

    var plainAlt = new StaticPropertyAlternative("anonymous", "Anonymous", "");
    plainAlt.setSelected(true);
    var alternatives = new StaticPropertyAlternatives("auth", "Auth", "");
    alternatives.setAlternatives(List.of(plainAlt));

    var adapter = new AdapterDescription();
    adapter.setElementId("adapter-matching");
    adapter.setName("Matching Adapter");
    adapter.setConfig(List.of(matching, alternatives));

    when(resourceManager.manageAdapters().getDb().findAll()).thenReturn(List.of(adapter));

    var overview = OverviewExportManager.getOverviewExport(resourceManager, true);
    var config = overview.getAdapters().get(0).getConfiguration();

    assertEquals(
        Map.of(
            "matchLeft", "https://example.org/left",
            "matchRight", "https://example.org/right"),
        config.get("match"));
    assertEquals(Map.of("anonymous", Boolean.TRUE), config.get("auth"));
  }
}
