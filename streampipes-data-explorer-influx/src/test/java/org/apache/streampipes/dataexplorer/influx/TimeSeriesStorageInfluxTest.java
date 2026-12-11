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

package org.apache.streampipes.dataexplorer.influx;


import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.dataexplorer.influx.client.InfluxClientProvider;
import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.runtime.EventFactory;
import org.apache.streampipes.model.runtime.SchemaInfo;
import org.apache.streampipes.model.runtime.SourceInfo;
import org.apache.streampipes.model.schema.EventSchema;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.test.generator.EventPropertyListTestBuilder;
import org.apache.streampipes.test.generator.EventPropertyNestedTestBuilder;
import org.apache.streampipes.test.generator.EventPropertyPrimitiveTestBuilder;
import org.apache.streampipes.test.generator.EventSchemaTestBuilder;
import org.apache.streampipes.vocabulary.SO;
import org.apache.streampipes.vocabulary.XSD;

import org.influxdb.InfluxDB;
import org.influxdb.dto.BatchPoints;
import org.influxdb.dto.Point;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TimeSeriesStorageInfluxTest {

  private InfluxDB influxDBMock;

  private RawFieldSerializer serializer;

  private static final String EXPECTED_MEASUREMENT = "testMeasure";
  private static final String DISPLAY_NAME = "Test measure display name";
  private static final String FIELD_NAME = "testId";
  private static final String TIMESTAMP = "timestamp";
  private static final long SAMPLE_TIMESTAMP = 1701270890000L;

  @BeforeEach
  public void setUp() {
    influxDBMock = Mockito.mock(InfluxDB.class);
    serializer = new RawFieldSerializer();
  }

  @Test
  public void onEventNull() {
    var influxStore = getInfluxStore(new EventSchema());
    assertThrows(SpRuntimeException.class, () -> influxStore.onEvent(null));
  }


  @Test
  public void onEventWithInteger() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1)
        .build();

    var actualPoint = testEventWithOneField(XSD.INTEGER, 1);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithIntegerFloatValue() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1.0)
        .build();

    var actualPoint = testEventWithOneField(XSD.INTEGER, 1.0f);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithLong() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1L)
        .build();

    var actualPoint = testEventWithOneField(XSD.LONG, 1L);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithLongFloatValue() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1.0)
        .build();

    var actualPoint = testEventWithOneField(XSD.LONG, 1.0f);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithFloat() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1.0)
        .build();

    var actualPoint = testEventWithOneField(XSD.FLOAT, 1.0f);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithFloatKeepsDecimalPrecision() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1.03)
        .build();

    var actualPoint = testEventWithOneField(XSD.FLOAT, 1.03);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithDouble() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1.0)
        .build();

    var actualPoint = testEventWithOneField(XSD.DOUBLE, 1.0);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithBoolean() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, true)
        .build();

    var actualPoint = testEventWithOneField(XSD.BOOLEAN, true);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithNumber() throws URISyntaxException {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, 1.0)
        .build();

    var actualPoint = testEventWithOneField(new URI(SO.NUMBER), 1.0);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithString() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, "testValue")
        .build();

    var actualPoint = testEventWithOneField(XSD.STRING, "testValue");

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithStringSpecialCharacters() {
    var value = "abc=;,\nquoted \"value\"\r\n";
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, value)
        .build();

    var actualPoint = testEventWithOneField(
        XSD.STRING,
        value
    );

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventReservedKeyWord() {
    // name is a reserved keyword
    var fieldName = "name";
    var sanitizedFieldName = "name_";
    var value = 1;

    var expected = getPointBuilderWithTimestamp()
        .addField(sanitizedFieldName, value)
        .build();

    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName(sanitizedFieldName)
                .withRuntimeType(XSD.INTEGER)
                .build())
        .build();

    var event = getEvent(eventSchema, Map.of(fieldName, value));

    var influxStore = getInfluxStore(eventSchema);

    var actualPoint = executeOnEvent(influxStore, event);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithTag() {
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, "value")
        .tag("id", "id1")
        .build();

    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName(FIELD_NAME)
                .withRuntimeType(XSD.STRING)
                .build())
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName("id")
                .withRuntimeType(XSD.STRING)
                .withPropertyScope(PropertyScope.DIMENSION_PROPERTY)
                .build())
        .build();

    var event = getEvent(eventSchema, Map.of(FIELD_NAME, "value", "id", "id1"));

    var influxStore = getInfluxStore(eventSchema);

    var actualPoint = executeOnEvent(influxStore, event);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithTagSpecialCharacters() {
    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName(FIELD_NAME)
                .withRuntimeType(XSD.STRING)
                .build())
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName("id")
                .withRuntimeType(XSD.STRING)
                .withPropertyScope(PropertyScope.DIMENSION_PROPERTY)
                .build())
        .build();

    var event = getEvent(eventSchema, Map.of(FIELD_NAME, "value", "id", "line\nbreak"));

    var influxStore = getInfluxStore(eventSchema);

    var actualPoint = executeOnEvent(influxStore, event);
    var lineProtocol = actualPoint.lineProtocol(TimeUnit.MILLISECONDS);

    assertFalse(lineProtocol.contains("\n"));
    assertTrue(lineProtocol.contains(",id=line\\nbreak "));
  }


  @Test
  public void onEventWithNestedProperty() {
    Map<String, Object> value = new HashMap<>();
    value.put("one", "two");

    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, serializer.serialize(value))
        .build();

    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyNestedTestBuilder
                .create()
                .withRuntimeName(FIELD_NAME)
                .build())
        .build();

    var event = getEvent(eventSchema, Map.of(FIELD_NAME, value));

    var influxStore = getInfluxStore(eventSchema);

    var actualPoint = executeOnEvent(influxStore, event);

    assertEquals(expected, actualPoint);
  }

  @Test
  public void onEventWithJsonValueForPrimitivePropertyWarnsOnceAndPreservesValidFields() {
    var expected = getPointBuilderWithTimestamp()
        .addField("valid", "value")
        .build();

    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName(FIELD_NAME)
                .withRuntimeType(XSD.STRING)
                .build())
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName("valid")
                .withRuntimeType(XSD.STRING)
                .build())
        .build();

    var event = getEvent(eventSchema, Map.of(FIELD_NAME, Map.of("key", "value"), "valid", "value"));

    var warnings = new ArrayList<Map.Entry<String, String>>();
    var influxStore = getInfluxStore(eventSchema, false,
        (title, details) -> warnings.add(Map.entry(title, details)));

    influxStore.onEvent(event);
    influxStore.onEvent(event);

    var points = ArgumentCaptor.forClass(Point.class);
    Mockito.verify(influxDBMock, Mockito.times(2)).write(points.capture());
    assertEquals(List.of(expected, expected), points.getAllValues());
    assertEquals(List.of(Map.entry("Invalid field ignored",
        "Event property 'testId' is declared as primitive in the schema but received NestedField.")), warnings);
  }

  @Test
  public void malformedFieldsWarnOncePerRuntimeNameAcrossEvents() {
    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName("first")
            .withRuntimeType(XSD.STRING)
            .build())
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName("second")
            .withRuntimeType(XSD.STRING)
            .build())
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName("third")
            .withRuntimeType(XSD.STRING)
            .build())
        .build();
    var warnings = new ArrayList<String>();
    var influxStore = getInfluxStore(eventSchema, false, (title, details) -> warnings.add(details));
    var malformedValue = Map.of("key", "value");
    var firstEvent = getEvent(eventSchema, Map.of("first", malformedValue, "second", malformedValue));

    influxStore.onEvent(firstEvent);
    influxStore.onEvent(firstEvent);
    assertEquals(List.of(
        "Event property 'first' is declared as primitive in the schema but received NestedField.",
        "Event property 'second' is declared as primitive in the schema but received NestedField."
    ), warnings);

    var laterEvent = getEvent(eventSchema,
        Map.of("first", malformedValue, "second", malformedValue, "third", malformedValue));
    influxStore.onEvent(laterEvent);
    influxStore.onEvent(laterEvent);
    assertEquals(List.of(
        "Event property 'first' is declared as primitive in the schema but received NestedField.",
        "Event property 'second' is declared as primitive in the schema but received NestedField.",
        "Event property 'third' is declared as primitive in the schema but received NestedField."
    ), warnings);
    Mockito.verifyNoInteractions(influxDBMock);
  }

  @Test
  public void onEventWithOnlyMalformedFieldsSkipsEmptyPointsAndRecovers() {
    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName(FIELD_NAME)
            .withRuntimeType(XSD.STRING)
            .build())
        .build();
    var warnings = new ArrayList<String>();
    var influxStore = getInfluxStore(eventSchema, false, (title, details) -> warnings.add(details));

    influxStore.onEvent(getEvent(eventSchema, Map.of(FIELD_NAME, Map.of("key", "value"))));
    influxStore.onEvent(getEvent(eventSchema, Map.of(FIELD_NAME, List.of("value"))));

    Mockito.verifyNoInteractions(influxDBMock);
    assertEquals(1, warnings.size());

    var actualPoint = executeOnEvent(influxStore, getEvent(eventSchema, Map.of(FIELD_NAME, "valid")));
    assertEquals(getPointBuilderWithTimestamp().addField(FIELD_NAME, "valid").build(), actualPoint);
  }

  @Test
  public void malformedFieldDoesNotDiscardValidValueWithDuplicateFiltering() {
    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName("valid")
            .withRuntimeType(XSD.STRING)
            .build())
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName(FIELD_NAME)
            .withRuntimeType(XSD.STRING)
            .build())
        .build();
    var warnings = new ArrayList<String>();
    var influxStore = getInfluxStore(eventSchema, true, (title, details) -> warnings.add(details));
    var event = getEvent(eventSchema, Map.of("valid", "value", FIELD_NAME, Map.of("key", "value")));

    influxStore.onEvent(event);
    influxStore.onEvent(event);

    var points = ArgumentCaptor.forClass(Point.class);
    Mockito.verify(influxDBMock).write(points.capture());
    assertEquals(getPointBuilderWithTimestamp().addField("valid", "value").build(), points.getValue());
    assertEquals(1, warnings.size());
  }

  @Test
  public void onEventWithListProperty() {
    String[] value = {"one", "two"};
    var expected = getPointBuilderWithTimestamp()
        .addField(FIELD_NAME, serializer.serialize(value))
        .build();

    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyListTestBuilder
                .create()
                .withRuntimeName(FIELD_NAME)
                .build())
        .build();

    var event = getEvent(eventSchema, Map.of(FIELD_NAME, value));

    var influxStore = getInfluxStore(eventSchema);

    var actualPoint = executeOnEvent(influxStore, event);

    assertEquals(expected, actualPoint);
  }

  /**
   * Initialize a Point builder with a timestamp
   */
  @Test
  public void onEventsWritesAllPointsInOneBatch() {
    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName(FIELD_NAME)
            .withRuntimeType(XSD.INTEGER)
            .build())
        .build();
    var events = IntStream.range(0, 3)
        .mapToObj(i -> getEvent(eventSchema, Map.of(FIELD_NAME, i)))
        .toList();

    getInfluxStore(eventSchema).onEvents(events);

    var captor = ArgumentCaptor.forClass(BatchPoints.class);
    Mockito.verify(influxDBMock).write(captor.capture());
    Mockito.verify(influxDBMock, Mockito.never()).write(ArgumentMatchers.any(Point.class));
    assertEquals(3, captor.getValue().getPoints().size());
    assertEquals(getPointBuilderWithTimestamp().addField(FIELD_NAME, 2).build(),
        captor.getValue().getPoints().get(2));
  }

  @Test
  public void onEventsSplitsLargeBatches() {
    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName(FIELD_NAME)
            .withRuntimeType(XSD.INTEGER)
            .build())
        .build();
    var events = IntStream.range(0, TimeSeriesStorageInflux.MAX_POINTS_PER_WRITE + 1)
        .mapToObj(i -> getEvent(eventSchema, Map.of(FIELD_NAME, i)))
        .toList();

    getInfluxStore(eventSchema).onEvents(events);

    var captor = ArgumentCaptor.forClass(BatchPoints.class);
    Mockito.verify(influxDBMock, Mockito.times(2)).write(captor.capture());
    assertEquals(TimeSeriesStorageInflux.MAX_POINTS_PER_WRITE, captor.getAllValues().get(0).getPoints().size());
    assertEquals(1, captor.getAllValues().get(1).getPoints().size());
  }

  @Test
  public void onEventsSkipsEventsWithoutFields() {
    var eventSchema = getEventSchemaBuilderWithTimestamp().build();
    var events = List.of(getEvent(eventSchema, Map.of()));

    getInfluxStore(eventSchema).onEvents(events);

    Mockito.verify(influxDBMock, Mockito.never()).write(ArgumentMatchers.any(BatchPoints.class));
  }

  @Test
  public void closeOnlyFlushesSharedClient() {
    var measure = new DatasetMetadata(DISPLAY_NAME, "s0::%s".formatted(TIMESTAMP),
        getEventSchemaBuilderWithTimestamp().build());
    measure.setStorageName(EXPECTED_MEASUREMENT);

    new TimeSeriesStorageInflux(measure, false, influxDBMock, false, (title, details) -> { }).close();

    Mockito.verify(influxDBMock).flush();
    Mockito.verify(influxDBMock, Mockito.never()).close();
  }

  @Test
  public void onEventNormalizesLegacySelectorsWithoutDuplicates() {
    var schema = legacyEventSchema();
    var event = legacyEvent();
    var store = getInfluxStore(schema);

    assertEquals(getPointBuilderWithTimestamp().addField(FIELD_NAME, 1).build(), executeOnEvent(store, event));
    assertEquals(Set.of("s0::timestamp", "s0::" + FIELD_NAME), event.getFields().keySet());
    store.onEvent(event);
    assertEquals(2, event.getFields().size());
  }

  @Test
  public void onEventsSupportsLegacyAndFactorySelectors() {
    var schema = legacyEventSchema();
    var legacy = legacyEvent();
    var factory = getEvent(schema, Map.of(FIELD_NAME, 1));

    getInfluxStore(schema).onEvents(List.of(legacy, factory));

    var captor = ArgumentCaptor.forClass(BatchPoints.class);
    Mockito.verify(influxDBMock).write(captor.capture());
    var expected = getPointBuilderWithTimestamp().addField(FIELD_NAME, 1).build();
    assertEquals(List.of(expected, expected), captor.getValue().getPoints());
    assertEquals(factory.getFields().keySet(), legacy.getFields().keySet());
  }

  @Test
  public void normalizationPreservesExistingSelectors() {
    var schema = legacyEventSchema();
    var event = getEvent(schema, Map.of(FIELD_NAME, 1));
    event.addField(TIMESTAMP, 0L);

    var actual = executeOnEvent(getInfluxStore(schema), event);

    assertEquals(getPointBuilderWithTimestamp().addField(FIELD_NAME, 1).build(), actual);
    assertEquals(2, event.getFields().size());
  }

  @Test
  public void onEventPreservesExplicitDatasetTimestampSelector() {
    var event = datasetImportEvent("s0::timestamp");
    var actual = executeOnEvent(getInfluxStore(legacyEventSchema()), event);

    assertEquals(getPointBuilderWithTimestamp().addField(FIELD_NAME, 1).build(), actual);
    assertEquals(SAMPLE_TIMESTAMP, event.getFieldBySelector("s0::timestamp").getAsPrimitive().getAsLong());
    assertFalse(event.getFields().containsKey("o::s0::timestamp"));
  }

  @Test
  public void onEventsPreservesExplicitDatasetTimestampSelector() {
    var event = datasetImportEvent("s0::timestamp");
    var store = getInfluxStore(legacyEventSchema());
    store.onEvents(List.of(event));

    var captor = ArgumentCaptor.forClass(BatchPoints.class);
    Mockito.verify(influxDBMock).write(captor.capture());
    assertEquals(List.of(getPointBuilderWithTimestamp().addField(FIELD_NAME, 1).build()),
        captor.getValue().getPoints());
    assertEquals(Set.of("o::timestamp", "o::" + FIELD_NAME, "s0::timestamp"), event.getFields().keySet());
  }

  @Test
  public void onEventsWritesDatasetImportWithUnprefixedTimestamp() {
    var measure = new DatasetMetadata(DISPLAY_NAME, TIMESTAMP, legacyEventSchema());
    measure.setStorageName(EXPECTED_MEASUREMENT);
    var store = new TimeSeriesStorageInflux(measure, false, influxDBMock, false, (title, details) -> { });

    store.onEvents(List.of(datasetImportEvent(TIMESTAMP)));

    var captor = ArgumentCaptor.forClass(BatchPoints.class);
    Mockito.verify(influxDBMock).write(captor.capture());
    assertEquals(List.of(getPointBuilderWithTimestamp().addField(FIELD_NAME, 1).build()),
        captor.getValue().getPoints());
  }

  @Test
  public void missingTimestampSelectorReportsWhichDatasetFieldFailed() {
    var store = getInfluxStore(legacyEventSchema());
    var event = EventFactory.fromMap(Map.of(TIMESTAMP, SAMPLE_TIMESTAMP, FIELD_NAME, 1));

    var error = assertThrows(SpRuntimeException.class, () -> store.onEvents(List.of(event)));

    assertTrue(error.getMessage().contains("s0::timestamp"));
    assertTrue(error.getMessage().contains(DISPLAY_NAME));
    Mockito.verifyNoInteractions(influxDBMock);
  }

  private Event datasetImportEvent(String timestampField) {
    // Match DatasetWriter: default factory prefix "o", followed by the configured timestamp field.
    var event = EventFactory.fromMap(Map.of(TIMESTAMP, SAMPLE_TIMESTAMP, FIELD_NAME, 1));
    event.addField(timestampField, event.getFieldByRuntimeName(TIMESTAMP).getAsPrimitive().getAsLong());
    return event;
  }

  private Event legacyEvent() {
    var event = new Event(new SourceInfo("test-topic", "s0"));
    event.addField(TIMESTAMP, SAMPLE_TIMESTAMP);
    event.addField(FIELD_NAME, 1);
    return event;
  }

  private EventSchema legacyEventSchema() {
    return getEventSchemaBuilderWithTimestamp()
        .withEventProperty(EventPropertyPrimitiveTestBuilder.create()
            .withRuntimeName(FIELD_NAME)
            .withRuntimeType(XSD.INTEGER)
            .build())
        .build();
  }

  private Point.Builder getPointBuilderWithTimestamp() {
    return Point.measurement(EXPECTED_MEASUREMENT)
                .time(SAMPLE_TIMESTAMP, TimeUnit.MILLISECONDS);
  }


  /**
   * Executes the onEvent method and returns the resuting data point using an argument captor
   */
  private Point executeOnEvent(TimeSeriesStorageInflux timeSeriesStorageInflux, Event event) {
    timeSeriesStorageInflux.onEvent(event);
    var pointArgumentCaptor = ArgumentCaptor.forClass(Point.class);

    Mockito.verify(influxDBMock).write(pointArgumentCaptor.capture());

    return pointArgumentCaptor.getValue();
  }

  /**
   * Creates an event with the given data and a timestamp
   */
  private Event getEvent(EventSchema eventSchema, Map<String, Object> inputData) {
    Map<String, Object> data = new HashMap<>();
    data.put(TIMESTAMP, SAMPLE_TIMESTAMP);
    data.putAll(inputData);

    return EventFactory.fromMap(
        data,
        new SourceInfo("test-topic", "s0"),
        new SchemaInfo(eventSchema, new ArrayList<>())
    );
  }


  /**
   * This convenience method is used to test all cases for the different supported data types
   */
  private Point testEventWithOneField(
      URI type,
      Object value
  ) {

    var eventSchema = getEventSchemaBuilderWithTimestamp()
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName(FIELD_NAME)
                .withRuntimeType(type)
                .build())
        .build();


    var event = EventFactory.fromMap(
        Map.of(TIMESTAMP, SAMPLE_TIMESTAMP, FIELD_NAME, value),
        new SourceInfo("test-topic", "s0"),
        new SchemaInfo(eventSchema, new ArrayList<>())
    );

    var influxStore = getInfluxStore(eventSchema);

    influxStore.onEvent(event);
    var pointArgumentCaptor = ArgumentCaptor.forClass(Point.class);

    Mockito.verify(influxDBMock).write(pointArgumentCaptor.capture());
    return pointArgumentCaptor.getValue();
  }

  /**
   * Returns the event schema builder with a default timestamp property
   */
  private EventSchemaTestBuilder getEventSchemaBuilderWithTimestamp() {
    return EventSchemaTestBuilder
        .create()
        .withEventProperty(
            EventPropertyPrimitiveTestBuilder
                .create()
                .withRuntimeName(TIMESTAMP)
                .build());
  }

  /**
   * Initializes an influx store with the given event schema
   */
  private TimeSeriesStorageInflux getInfluxStore(EventSchema eventSchema) {
    return getInfluxStore(eventSchema, false, (title, details) -> { });
  }

  private TimeSeriesStorageInflux getInfluxStore(EventSchema eventSchema,
                                                boolean ignoreDuplicates,
                                                BiConsumer<String, String> warningReporter) {

    DatasetMetadata measure = new DatasetMetadata(
        DISPLAY_NAME,
        "s0::%s".formatted(TIMESTAMP),
        eventSchema
    );
    measure.setStorageName(EXPECTED_MEASUREMENT);

    var influxClientProviderMock = Mockito.mock(InfluxClientProvider.class);
    Mockito.when(influxClientProviderMock.getSetUpInfluxDBClient((Environment) ArgumentMatchers.any()))
           .thenReturn(influxDBMock);

    return new TimeSeriesStorageInflux(measure, ignoreDuplicates, null, influxClientProviderMock, warningReporter);
  }

}
