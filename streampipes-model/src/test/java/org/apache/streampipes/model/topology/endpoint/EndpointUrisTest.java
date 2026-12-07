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

package org.apache.streampipes.model.topology.endpoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EndpointUrisTest {

  @Test
  void shouldLowercaseSchemeAndHostAndStripTrailingSlashes() {
    assertEquals("opc.tcp://plc-01:4840/milo", EndpointUris.of("OPC.TCP://PLC-01:4840/milo/", -1));
    assertEquals("http://my_host.local:8080/api", EndpointUris.of("http://My_Host.local:8080/api//", -1));
    assertEquals("tcp://[::1]:1883", EndpointUris.of("tcp://[::1]:1883", -1));
  }

  @Test
  void shouldBuildUriFromSeparateHostAndPort() {
    assertEquals("pulsar://broker.plant.local:6651", EndpointUris.ofHostAndPort("pulsar", " Broker.Plant.local ", 6651, 6650));
    assertEquals("pulsar://broker:6650", EndpointUris.ofHostAndPort("pulsar", "broker", null, 6650));
    assertEquals("pulsar://broker:7000", EndpointUris.ofHostAndPort("pulsar", "pulsar://broker:7000", 6651, 6650));
    assertEquals("ws://robot", EndpointUris.ofHostAndPort("ws", "robot", 0, -1));
    assertNull(EndpointUris.ofHostAndPort("ws", " ", 9090, -1));
  }

  @Test
  void shouldAddDefaultPortOnlyWhenMissing() {
    assertEquals("opc.tcp://plc-01:4840", EndpointUris.of("opc.tcp://plc-01", 4840));
    assertEquals("opc.tcp://plc-01:4841", EndpointUris.of("opc.tcp://plc-01:4841", 4840));
    assertEquals("http://host", EndpointUris.of("http://host", -1));
  }

  @Test
  void shouldAddDefaultSchemeToBareHosts() {
    assertEquals("s7://10.0.5.3:102", EndpointUris.of("10.0.5.3", "s7", 102));
    assertEquals("kafka://kafka-1:9093", EndpointUris.of("kafka-1:9093", "kafka", 9092));
    assertThrows(IllegalArgumentException.class, () -> EndpointUris.of("10.0.5.3", -1));
  }

  @Test
  void shouldRemoveUserInfoQueryAndFragment() {
    assertEquals("tcp://broker.plant.local:1883",
        EndpointUris.of("tcp://user:secret@Broker.Plant.local", 1883));
    assertEquals("mqtts://broker:8883", EndpointUris.of("mqtts://broker?token=abc#frag", 8883));
  }

  @Test
  void shouldReturnNullForBlankInput() {
    assertNull(EndpointUris.of(null, -1));
    assertNull(EndpointUris.of("   ", 80));
  }

  @Test
  void shouldExtractScheme() {
    assertEquals("ssl", EndpointUris.scheme("SSL://broker:8883"));
    assertNull(EndpointUris.scheme("broker:8883"));
    assertNull(EndpointUris.scheme(null));
  }
}
