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

package org.apache.streampipes.extensions.connectors.plc.adapter;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;
import org.apache.streampipes.extensions.connectors.plc.adapter.generic.model.Plc4xLabels;
import org.apache.streampipes.extensions.connectors.plc.adapter.modbus.Plc4xModbusAdapter;
import org.apache.streampipes.extensions.connectors.plc.adapter.s7.Plc4xS7Adapter;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.SunSpecLabels;
import org.apache.streampipes.model.topology.endpoint.EndpointAttribute;
import org.apache.streampipes.model.topology.endpoint.EndpointDirection;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlcEndpointResolverTest {

  @Test
  void shouldResolveS7WithDefaultPort() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(Plc4xS7Adapter.PLC_IP, String.class)).thenReturn("192.168.0.10");
    when(extractor.singleValueParameter(Plc4xS7Adapter.PLC_POLLING_INTERVAL, Integer.class)).thenReturn(1000);

    var endpoint = PlcEndpointResolver.resolveS7(extractor).get(0);

    assertEquals("s7://192.168.0.10:102", endpoint.getUri());
    assertEquals("S7", endpoint.getProtocol());
    assertEquals(EndpointDirection.INBOUND, endpoint.getDirection());
    assertEquals("1000", value(endpoint, PlcEndpointResolver.ATTR_POLLING_INTERVAL));
  }

  @Test
  void shouldResolveModbusWithPortAndUnitId() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(Plc4xModbusAdapter.PLC_IP, String.class)).thenReturn("Press-2.plant");
    when(extractor.singleValueParameter(Plc4xModbusAdapter.PLC_PORT, Integer.class)).thenReturn(5020);
    when(extractor.singleValueParameter(Plc4xModbusAdapter.PLC_NODE_ID, Integer.class)).thenReturn(3);

    var endpoint = PlcEndpointResolver.resolveModbus(extractor).get(0);

    assertEquals("modbus-tcp://press-2.plant:5020", endpoint.getUri());
    assertEquals("Modbus TCP", endpoint.getProtocol());
    assertEquals("3", value(endpoint, PlcEndpointResolver.ATTR_UNIT_ID));
  }

  @Test
  void shouldResolveSunSpecAsTheModbusDevice() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(SunSpecLabels.HOST, String.class)).thenReturn("192.168.1.50");
    when(extractor.singleValueParameter(SunSpecLabels.PORT, Integer.class)).thenReturn(502);
    when(extractor.singleValueParameter(SunSpecLabels.UNIT_ID, Integer.class)).thenReturn(126);
    when(extractor.singleValueParameter(SunSpecLabels.POLLING_INTERVAL, Integer.class)).thenReturn(5000);

    var endpoint = PlcEndpointResolver.resolveSunSpec(extractor).get(0);

    assertEquals("modbus-tcp://192.168.1.50:502", endpoint.getUri(), "the same endpoint as the Modbus adapters");
    assertEquals("SunSpec (Modbus TCP)", endpoint.getProtocol());
    assertEquals("126", value(endpoint, PlcEndpointResolver.ATTR_UNIT_ID));
    assertEquals("5000", value(endpoint, PlcEndpointResolver.ATTR_POLLING_INTERVAL));
  }

  @Test
  void shouldResolveGenericDriversToThePlcWithoutDriverOptions() {
    var extractor = mock(IStaticPropertyExtractor.class);
    when(extractor.singleValueParameter(Plc4xLabels.PLC_IP, String.class)).thenReturn("10.0.0.5");
    when(extractor.selectedSingleValue(Plc4xLabels.SUPPORTED_TRANSPORTS, String.class)).thenReturn("tcp");

    var s7 = PlcEndpointResolver.resolveGeneric(extractor, "s7", "Siemens S7 (Basic)").get(0);

    assertEquals("s7://10.0.0.5:102", s7.getUri(), "the same endpoint as the dedicated S7 adapter");
    assertEquals("Siemens S7 (Basic)", s7.getProtocol());
    assertEquals("tcp", value(s7, PlcEndpointResolver.ATTR_TRANSPORT));
    assertEquals("ads://10.0.0.5:48898", PlcEndpointResolver.uri("ads", "10.0.0.5"));
    assertEquals("opc.tcp://10.0.0.5:4840", PlcEndpointResolver.uri("opcua", "10.0.0.5"),
        "the same endpoint as the OPC UA connector");
    assertEquals("eip://plc:2222", PlcEndpointResolver.uri("eip", "plc:2222?backplane=1"));
    assertEquals("c-bus://plc", PlcEndpointResolver.uri("c-bus", "plc"));
  }

  private String value(ExternalEndpoint endpoint, String key) {
    return endpoint.getAttributes().stream()
        .filter(attribute -> key.equals(attribute.getKey()))
        .map(EndpointAttribute::getValue)
        .findFirst()
        .orElse(null);
  }
}
