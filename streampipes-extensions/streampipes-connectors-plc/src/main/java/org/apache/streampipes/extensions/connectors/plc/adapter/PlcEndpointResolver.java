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

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.extensions.connectors.plc.adapter.generic.model.Plc4xLabels;
import org.apache.streampipes.extensions.connectors.plc.adapter.modbus.Plc4xModbusAdapter;
import org.apache.streampipes.extensions.connectors.plc.adapter.s7.Plc4xS7Adapter;
import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.SunSpecLabels;
import org.apache.streampipes.model.topology.endpoint.EndpointUris;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import java.util.List;
import java.util.Map;

/**
 * The PLC a PLC4X adapter reads from, as {@code <protocol>://host[:port]}.
 *
 * <p>The URI names the PLC, not the PLC4X connection string: driver variants such as
 * {@code s7-light} and the transport and driver options are left out, so that one PLC is one
 * endpoint whichever adapter reads it. The OPC UA driver is written as {@code opc.tcp://}, like
 * the OPC UA connector does it.</p>
 */
public final class PlcEndpointResolver {

  public static final String ATTR_TRANSPORT = "transport";
  public static final String ATTR_UNIT_ID = "unitId";
  public static final String ATTR_POLLING_INTERVAL = "pollingIntervalMs";

  private static final String S7 = "s7";
  private static final String MODBUS_TCP = "modbus-tcp";

  /** Ports PLCs listen on unless configured otherwise. */
  private static final Map<String, Integer> DEFAULT_PORTS = Map.of(
      S7, 102,
      MODBUS_TCP, 502,
      "ads", 48898,
      "eip", 44818,
      "logix", 44818,
      "knxnet-ip", 3671,
      "opc.tcp", 4840);

  /** Protocol codes whose endpoints are written with another scheme. */
  private static final Map<String, String> SCHEMES = Map.of("opcua", "opc.tcp");

  private PlcEndpointResolver() {
  }

  public static List<ExternalEndpoint> resolveS7(IParameterExtractor extractor) {
    var host = extractor.singleValueParameter(Plc4xS7Adapter.PLC_IP, String.class);
    return List.of(ExternalEndpoint.inbound(uri(S7, host), "S7")
        .withAttribute(ATTR_POLLING_INTERVAL, "Polling interval (ms)",
            text(extractor.singleValueParameter(Plc4xS7Adapter.PLC_POLLING_INTERVAL, Integer.class))));
  }

  public static List<ExternalEndpoint> resolveModbus(IParameterExtractor extractor) {
    var host = extractor.singleValueParameter(Plc4xModbusAdapter.PLC_IP, String.class);
    var port = extractor.singleValueParameter(Plc4xModbusAdapter.PLC_PORT, Integer.class);
    return List.of(ExternalEndpoint.inbound(
            EndpointUris.ofHostAndPort(MODBUS_TCP, host, port, DEFAULT_PORTS.get(MODBUS_TCP)), "Modbus TCP")
        .withAttribute(ATTR_UNIT_ID, "Unit ID",
            text(extractor.singleValueParameter(Plc4xModbusAdapter.PLC_NODE_ID, Integer.class))));
  }

  public static List<ExternalEndpoint> resolveSunSpec(IParameterExtractor extractor) {
    var host = extractor.singleValueParameter(SunSpecLabels.HOST, String.class);
    var port = extractor.singleValueParameter(SunSpecLabels.PORT, Integer.class);
    return List.of(ExternalEndpoint.inbound(
            EndpointUris.ofHostAndPort(MODBUS_TCP, host, port, DEFAULT_PORTS.get(MODBUS_TCP)), "SunSpec (Modbus TCP)")
        .withAttribute(ATTR_UNIT_ID, "Unit ID",
            text(extractor.singleValueParameter(SunSpecLabels.UNIT_ID, Integer.class)))
        .withAttribute(ATTR_POLLING_INTERVAL, "Polling interval (ms)",
            text(extractor.singleValueParameter(SunSpecLabels.POLLING_INTERVAL, Integer.class))));
  }

  /**
   * @param protocolCode the PLC4X driver's protocol code, e.g. {@code s7}, {@code ads}, {@code modbus-tcp}
   * @param protocolName the driver's protocol name, shown as protocol of the endpoint
   */
  public static List<ExternalEndpoint> resolveGeneric(IParameterExtractor extractor,
                                                      String protocolCode,
                                                      String protocolName) {
    return List.of(ExternalEndpoint.inbound(
            uri(protocolCode, extractor.singleValueParameter(Plc4xLabels.PLC_IP, String.class)), protocolName)
        .withAttribute(ATTR_TRANSPORT, "Transport",
            extractor.selectedSingleValue(Plc4xLabels.SUPPORTED_TRANSPORTS, String.class))
        .withAttribute(ATTR_POLLING_INTERVAL, "Polling interval (ms)",
            text(extractor.singleValueParameter(Plc4xLabels.PLC_POLLING_INTERVAL, Integer.class))));
  }

  /**
   * @param host the configured address, {@code host[:port]}, possibly followed by driver options
   */
  static String uri(String protocolCode, String host) {
    var scheme = SCHEMES.getOrDefault(protocolCode, protocolCode);
    return EndpointUris.ofHostAndPort(scheme, host, null, DEFAULT_PORTS.getOrDefault(scheme, -1));
  }

  private static String text(Integer value) {
    return value != null ? value.toString() : null;
  }
}
