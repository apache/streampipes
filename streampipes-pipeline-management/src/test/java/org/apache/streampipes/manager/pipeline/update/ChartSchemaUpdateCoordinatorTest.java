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

import org.apache.streampipes.model.dataset.DataExplorerWidgetHealthStatus;
import org.apache.streampipes.model.dataset.DataExplorerWidgetModel;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.EventPropertyPrimitive;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.serializers.json.JacksonSerializer;
import org.apache.streampipes.storage.api.explorer.IChartStorage;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;
import org.apache.streampipes.vocabulary.XSD;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartSchemaUpdateCoordinatorTest {

  private static final String MEASURE_NAME = "measure";
  private static final String DATASET_ID = "dataset-id";
  private static final ObjectMapper OBJECT_MAPPER = JacksonSerializer.getObjectMapper();
  private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
  };

  private final IDatasetMetadataStorage datasetStorage = mock(IDatasetMetadataStorage.class);

  @Test
  void makeUpdateInfo_ShouldSkipChartWhenAddedFieldsDoNotRemoveReferencedFields() {
    var widget = makeWidget(selectedField("temperature"));
    var updatedSchema = makeSchema(
        property("temperature", XSD.INTEGER),
        property("humidity", XSD.FLOAT)
    );

    var updateInfo = makeCoordinator().makeUpdateInfo(widget, List.of(dataset(updatedSchema)), updatedSchema);

    assertTrue(updateInfo.isEmpty());
  }

  @Test
  void makeUpdateInfo_ShouldSkipChartWhenRemovedFieldIsNotReferenced() {
    var widget = makeWidget(selectedField("temperature"), unselectedField("humidity"));
    var updatedSchema = makeSchema(property("temperature", XSD.INTEGER));

    var updateInfo = makeCoordinator().makeUpdateInfo(widget, List.of(dataset(updatedSchema)), updatedSchema);

    assertTrue(updateInfo.isEmpty());
  }

  @Test
  void makeUpdateInfo_ShouldRequireAttentionWhenSelectedQueryFieldWasRemoved() {
    var widget = makeWidget(selectedField("temperature"));
    var updatedSchema = makeSchema();

    var updateInfo = makeCoordinator().makeUpdateInfo(widget, List.of(dataset(updatedSchema)), updatedSchema).orElseThrow();

    assertFalse(updateInfo.isCanAutoMigrate());
    assertTrue(updateInfo.getAffectedFields().contains("temperature"));
  }

  @Test
  void makeUpdateInfo_ShouldSkipChartWhenVisualizationFieldWasRemoved() {
    var widget = makeWidget();
    widget.setVisualizationConfig(Map.of(
        "firstField",
        Map.of("runtimeName", "temperature", "fullDbName", "temperature")
    ));
    var updatedSchema = makeSchema();

    var updateInfo = makeCoordinator().makeUpdateInfo(widget, List.of(dataset(updatedSchema)), updatedSchema);

    assertTrue(updateInfo.isEmpty());
  }

  @Test
  void makeUpdateInfo_ShouldSkipChartForReferencedTypeChanges() {
    var widget = makeWidget(selectedField("temperature"));
    var updatedSchema = makeSchema(property("temperature", XSD.STRING));

    var updateInfo = makeCoordinator().makeUpdateInfo(widget, List.of(dataset(updatedSchema)), updatedSchema);

    assertTrue(updateInfo.isEmpty());
  }

  @Test
  void updateCharts_ShouldUpdateMeasureSchemaWhenOnlyUnreferencedFieldWasRemoved() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget(selectedField("temperature"), unselectedField("humidity"));
    var updatedSchema = makeSchema(property("temperature", XSD.INTEGER));
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateCharts(dataset(updatedSchema));

    var eventProperties = getMeasureEventProperties(widget);
    assertEquals(1, eventProperties.size());
    assertEquals("temperature", eventProperties.get(0).get("runtimeName"));
    verify(widgetStorage).updateElement(widget);
  }

  @Test
  void updateCharts_ShouldMarkWidgetAsRequiresAttentionWhenReferencedFieldWasRemoved() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget(selectedField("temperature"));
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateCharts(dataset(makeSchema()));

    assertTrue(getMeasureEventProperties(widget).isEmpty());
    assertEquals(DataExplorerWidgetHealthStatus.REQUIRES_ATTENTION, widget.getHealthStatus());
    assertEquals(
        List.of("temperature"),
        widget.getAffectedSchemaUpdateFields()
    );
    verify(widgetStorage).updateElement(widget);
  }

  @Test
  void updateCharts_ShouldUpdateAllMatchingSourceConfigs() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget(MEASURE_NAME, selectedField("temperature"));
    var secondSourceConfig = new HashMap<String, Object>();
    secondSourceConfig.put("measureName", MEASURE_NAME);
    secondSourceConfig.put("queryConfig", Map.of("fields", List.of()));
    secondSourceConfig.put("measure", makeMeasure(makeSchema(property("old", XSD.INTEGER))));
    var sourceConfigs = new java.util.ArrayList<>(getSourceConfigs(widget));
    sourceConfigs.add(secondSourceConfig);
    widget.setDataConfig(Map.of("sourceConfigs", sourceConfigs));
    var updatedSchema = makeSchema(property("temperature", XSD.INTEGER));
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateCharts(dataset(updatedSchema));

    assertEquals("temperature", getMeasureEventProperties(widget).get(0).get("runtimeName"));
    assertEquals(
        "temperature",
        getMeasureEventProperties(secondSourceConfig).get(0).get("runtimeName")
    );
    verify(widgetStorage).updateElement(widget);
  }

  @Test
  void updateCharts_ShouldOnlyCheckWidgetsWithMatchingMeasureName() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var unrelatedWidget = makeWidget("other-measure", selectedField("temperature"));
    when(widgetStorage.findAll()).thenReturn(List.of(unrelatedWidget));

    coordinator.updateCharts(dataset(makeSchema()));

    verify(widgetStorage, never()).updateElement(unrelatedWidget);
  }

  @Test
  void updateCharts_ShouldMatchByDatasetIdEvenIfTheNameDiffers() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget("old name", selectedField("temperature"));
    getSourceConfigs(widget).get(0).put("datasetId", DATASET_ID);
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateCharts(dataset(makeSchema(property("pressure", XSD.INTEGER))));

    assertEquals("pressure", getMeasureEventProperties(widget).get(0).get("runtimeName"));
    assertEquals(MEASURE_NAME, getSourceConfigs(widget).get(0).get("measureName"));
    verify(widgetStorage).updateElement(widget);
  }

  @Test
  void updateCharts_ShouldNotMatchByNameIfTheSourceConfigIsBoundToAnotherExistingDataset() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget(MEASURE_NAME, selectedField("temperature"));
    getSourceConfigs(widget).get(0).put("datasetId", "other-id");
    when(datasetStorage.getElementById("other-id")).thenReturn(new DatasetMetadata());
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateCharts(dataset(makeSchema()));

    verify(widgetStorage, never()).updateElement(widget);
  }

  @Test
  void updateCharts_ShouldFallBackToTheNameIfTheDatasetIdIsUnknown() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget(MEASURE_NAME, selectedField("temperature"));
    getSourceConfigs(widget).get(0).put("datasetId", "id-from-another-installation");
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateCharts(dataset(makeSchema(property("temperature", XSD.INTEGER))));

    assertEquals(DATASET_ID, getSourceConfigs(widget).get(0).get("datasetId"));
    verify(widgetStorage).updateElement(widget);
  }

  @Test
  void updateDatasetReferences_ShouldBindSourceConfigAndRefreshNameAndEmbeddedCopy() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget("old name", selectedField("removed"));
    getSourceConfigs(widget).get(0).put("datasetId", DATASET_ID);
    var unrelatedWidget = makeWidget("other-measure");
    when(widgetStorage.findAll()).thenReturn(List.of(widget, unrelatedWidget));
    var dataset = dataset(makeSchema(property("temperature", XSD.INTEGER)));
    dataset.setStorageName("table");

    coordinator.updateDatasetReferences(dataset);

    var sourceConfig = getSourceConfigs(widget).get(0);
    assertEquals(MEASURE_NAME, sourceConfig.get("measureName"));
    var embeddedCopy = (Map<?, ?>) sourceConfig.get("measure");
    assertEquals(MEASURE_NAME, embeddedCopy.get("measureName"));
    assertEquals("table", embeddedCopy.get("storageName"));
    assertEquals(DATASET_ID, embeddedCopy.get("elementId"));
    assertEquals(DataExplorerWidgetHealthStatus.OK, widget.getHealthStatus());
    verify(widgetStorage).updateElement(widget);
    verify(widgetStorage, never()).updateElement(unrelatedWidget);
  }

  @Test
  void updateDatasetReferences_ShouldNotStoreChartsThatAreAlreadyUpToDate() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget(MEASURE_NAME);
    when(widgetStorage.findAll()).thenReturn(List.of(widget));
    var dataset = dataset(makeSchema(property("temperature", XSD.INTEGER)));

    coordinator.updateDatasetReferences(dataset);
    coordinator.updateDatasetReferences(dataset);

    verify(widgetStorage, times(1)).updateElement(widget);
  }

  @Test
  void updateBoundDatasetReferences_ShouldRefreshTheNameOfSourceConfigsBoundToTheDataset() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var widget = makeWidget("old name");
    getSourceConfigs(widget).get(0).put("datasetId", DATASET_ID);
    when(widgetStorage.findAll()).thenReturn(List.of(widget));

    coordinator.updateBoundDatasetReferences(dataset(makeSchema(property("temperature", XSD.INTEGER))));

    assertEquals(MEASURE_NAME, getSourceConfigs(widget).get(0).get("measureName"));
    verify(widgetStorage).updateElement(widget);
  }

  @Test
  void updateBoundDatasetReferences_ShouldLeaveSourceConfigsThatOnlyCarryTheNameOfTheDataset() {
    var widgetStorage = mock(IChartStorage.class);
    var coordinator = new ChartSchemaUpdateCoordinator(widgetStorage, datasetStorage);
    var unbound = makeWidget(MEASURE_NAME);
    var boundToDeletedDataset = makeWidget(MEASURE_NAME);
    getSourceConfigs(boundToDeletedDataset).get(0).put("datasetId", "deleted-id");
    when(widgetStorage.findAll()).thenReturn(List.of(unbound, boundToDeletedDataset));

    coordinator.updateBoundDatasetReferences(dataset(makeSchema(property("temperature", XSD.INTEGER))));

    assertEquals("deleted-id", getSourceConfigs(boundToDeletedDataset).get(0).get("datasetId"));
    verify(widgetStorage, never()).updateElement(any());
  }

  private DatasetMetadata dataset(EventSchema eventSchema) {
    var dataset = new DatasetMetadata(MEASURE_NAME, "s0::timestamp", eventSchema);
    dataset.setElementId(DATASET_ID);
    return dataset;
  }

  private ChartSchemaUpdateCoordinator makeCoordinator() {
    return new ChartSchemaUpdateCoordinator(mock(IChartStorage.class), datasetStorage);
  }

  private DataExplorerWidgetModel makeWidget(Map<String, Object>... fieldConfigs) {
    return makeWidget(MEASURE_NAME, fieldConfigs);
  }

  private DataExplorerWidgetModel makeWidget(String measureName,
                                             Map<String, Object>... fieldConfigs) {
    var widget = new DataExplorerWidgetModel();
    widget.setElementId("chart-1");
    widget.setBaseAppearanceConfig(Map.of("widgetTitle", "Chart"));
    widget.setVisualizationConfig(new HashMap<>());

    var queryConfig = new HashMap<String, Object>();
    queryConfig.put("fields", List.of(fieldConfigs));
    queryConfig.put("groupBy", List.of());
    queryConfig.put("selectedFilters", List.of());

    var sourceConfig = new HashMap<String, Object>();
    sourceConfig.put("measureName", measureName);
    sourceConfig.put("queryConfig", queryConfig);
    sourceConfig.put("measure", makeMeasure(makeSchema(property("temperature", XSD.INTEGER))));

    widget.setDataConfig(Map.of("sourceConfigs", List.of(sourceConfig)));
    return widget;
  }

  private Map<String, Object> makeMeasure(EventSchema eventSchema) {
    var measure = new DatasetMetadata(MEASURE_NAME, "s0::timestamp", eventSchema);
    measure.setSchemaVersion("1.1");
    return OBJECT_MAPPER.convertValue(measure, MAP_TYPE);
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> getSourceConfigs(DataExplorerWidgetModel widget) {
    return (List<Map<String, Object>>) widget.getDataConfig().get("sourceConfigs");
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> getMeasureEventProperties(DataExplorerWidgetModel widget) {
    return getMeasureEventProperties(getSourceConfigs(widget).get(0));
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> getMeasureEventProperties(Map<String, Object> sourceConfig) {
    var measure = (Map<String, Object>) sourceConfig.get("measure");
    var eventSchema = (Map<String, Object>) measure.get("eventSchema");
    return (List<Map<String, Object>>) eventSchema.get("eventProperties");
  }

  private Map<String, Object> selectedField(String runtimeName) {
    var fieldConfig = new HashMap<String, Object>();
    fieldConfig.put("runtimeName", runtimeName);
    fieldConfig.put("selected", true);
    return fieldConfig;
  }

  private Map<String, Object> unselectedField(String runtimeName) {
    var fieldConfig = new HashMap<String, Object>();
    fieldConfig.put("runtimeName", runtimeName);
    fieldConfig.put("selected", false);
    return fieldConfig;
  }

  private EventSchema makeSchema(EventProperty... properties) {
    return new EventSchema(List.of(properties));
  }

  private EventPropertyPrimitive property(String runtimeName,
                                          URI runtimeType) {
    var property = new EventPropertyPrimitive();
    property.setRuntimeName(runtimeName);
    property.setRuntimeType(runtimeType.toString());
    return property;
  }
}
