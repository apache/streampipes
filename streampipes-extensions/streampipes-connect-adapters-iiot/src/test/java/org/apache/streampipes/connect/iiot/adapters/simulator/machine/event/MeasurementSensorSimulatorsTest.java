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

package org.apache.streampipes.connect.iiot.adapters.simulator.machine.event;

import org.apache.streampipes.model.schema.EventProperty;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.apache.streampipes.connect.iiot.adapters.simulator.machine.MachineDataSimulatorUtils.HAS_SENSOR_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeasurementSensorSimulatorsTest {

  private static final long TIMESTAMP = 123_456L;
  private static final int SENSOR_INDEX = 7;

  private final SensorValueSimulator midpoint = new SensorValueSimulator() {
    @Override
    public double randomDoubleBetween(int min, int max) {
      return (min + max) / 2.0;
    }
  };

  @Test
  void flowSensorKeepsItsMeasurementsAndFaultFlag() throws JsonProcessingException {
    assertSensor(new FlowSimulator(midpoint), "flowrate",
        Map.of("mass_flow", 5.0, "volume_flow", 5.0, "temperature", 45.0, "density", 45.0,
            "sensor_fault_flags", false),
        Map.of("mass_flow", 5.0, "volume_flow", 5.0, "temperature", 90.0, "density", 45.0,
            "sensor_fault_flags", true),
        List.of("timestamp", "sensorId", "mass_flow", "volume_flow", "temperature", "density", "sensor_fault_flags"));
  }

  @Test
  void pressureSensorKeepsItsMeasurements() throws JsonProcessingException {
    assertSensor(new PressureSimulator(midpoint), "pressure",
        Map.of("pressure", 25.0), Map.of("pressure", 55.0),
        List.of("timestamp", "sensorId", "pressure"));
  }

  @Test
  void waterLevelSensorKeepsItsMeasurementsAndOverflowFlag() throws JsonProcessingException {
    assertSensor(new WaterlevelSimulator(midpoint), "level",
        Map.of("level", 25.0, "overflow", false), Map.of("level", 70.0, "overflow", true),
        List.of("timestamp", "sensorId", "level", "overflow"));
  }

  private void assertSensor(EventSimulator simulator, String sensorPrefix,
                            Map<String, Object> normal, Map<String, Object> alarm,
                            List<String> propertyNames) throws JsonProcessingException {
    String sensorId = String.format("%s%02d", sensorPrefix, SENSOR_INDEX);
    assertEquals(eventWithHeader(normal, sensorId, TIMESTAMP), simulator.buildEvent(0, SENSOR_INDEX, TIMESTAMP));
    assertEquals(eventWithHeader(alarm, sensorId, TIMESTAMP), simulator.buildEvent(1, SENSOR_INDEX, TIMESTAMP));

    var samples = simulator.getSampleData().getSamples();
    assertEquals(1, samples.size());
    var sample = samples.getFirst();
    long sampleTimestamp = assertInstanceOf(Long.class, sample.get("timestamp"));
    String sampleSensorId = String.format("%s%02d", sensorPrefix, 0);
    assertEquals(eventWithHeader(normal, sampleSensorId, sampleTimestamp), sample);

    var schema = simulator.getSchema();
    var properties = schema.getEventSchema().getEventProperties();
    assertEquals(propertyNames, properties.stream().map(EventProperty::getRuntimeName).toList());
    var sensorProperty = properties.get(1);
    assertEquals("Sensor ID", sensorProperty.getLabel());
    assertEquals("The ID of the sensor", sensorProperty.getDescription());
    assertEquals(HAS_SENSOR_ID, sensorProperty.getSemanticType());
    assertEquals(PropertyScope.DIMENSION_PROPERTY.name(), sensorProperty.getPropertyScope());

    var preview = JacksonSerializer.getObjectMapper(Map.of()).readTree(schema.getEventPreview().getFirst());
    assertEquals("sensor01", preview.get("sensorId").asText());
    assertTrue(preview.get("timestamp").isIntegralNumber());
  }

  private Map<String, Object> eventWithHeader(Map<String, Object> measurements, String sensorId, long timestamp) {
    var event = new HashMap<>(measurements);
    event.put("timestamp", timestamp);
    event.put("sensorId", sensorId);
    return event;
  }
}
