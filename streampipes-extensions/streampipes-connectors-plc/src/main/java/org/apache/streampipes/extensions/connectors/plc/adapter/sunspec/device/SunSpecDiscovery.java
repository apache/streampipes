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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.device;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the SunSpec register map of a device and lists its models.
 *
 * <p>A SunSpec map starts with the marker {@code "SunS"} ({@code 0x5375 0x6E53}) at one of the
 * well-known base addresses. Models follow back to back, each starting with its id and its length;
 * the id {@code 0xFFFF} ends the map.</p>
 */
public class SunSpecDiscovery {

  public static final List<Integer> DEFAULT_BASE_ADDRESSES = List.of(40000, 0, 50000);

  static final int MARKER_HIGH = 0x5375;
  static final int MARKER_LOW = 0x6E53;
  static final int END_MARKER = 0xFFFF;

  private static final Logger LOG = LoggerFactory.getLogger(SunSpecDiscovery.class);
  private static final int MAX_MODELS = 256;
  /** Number of addressable holding registers, 0 to 65535. */
  private static final int ADDRESS_SPACE = 0x10000;

  /**
   * @param baseAddress the address of the {@code "SunS"} marker, or {@code null} to try
   *                    {@link #DEFAULT_BASE_ADDRESSES}
   * @return the device's models in register order
   * @throws IOException if no SunSpec map is found or the model chain is inconsistent
   */
  public List<DiscoveredModel> discover(RegisterReader reader, Integer baseAddress) throws Exception {
    int base = baseAddress != null ? verifyBase(reader, baseAddress) : findBase(reader);
    return walkModels(reader, base + 2);
  }

  private int verifyBase(RegisterReader reader, int baseAddress) throws Exception {
    if (!hasMarker(reader.read(baseAddress, 2))) {
      throw new IOException("No SunSpec marker 'SunS' found at address " + baseAddress
          + ". Check the base address, the unit ID and that SunSpec over Modbus is enabled on the device");
    }
    return baseAddress;
  }

  private int findBase(RegisterReader reader) throws IOException {
    Exception lastError = null;
    for (int candidate : DEFAULT_BASE_ADDRESSES) {
      try {
        if (hasMarker(reader.read(candidate, 2))) {
          return candidate;
        }
      } catch (Exception e) {
        LOG.debug("No SunSpec marker readable at address {}: {}", candidate, e.getMessage());
        lastError = e;
      }
    }
    var message = "No SunSpec marker 'SunS' found at addresses " + DEFAULT_BASE_ADDRESSES
        + ". Check the unit ID and that SunSpec over Modbus is enabled on the device";
    throw lastError != null
        ? new IOException(message + ". Last error: " + lastError.getMessage(), lastError)
        : new IOException(message);
  }

  private static boolean hasMarker(int[] registers) {
    return registers.length >= 2 && registers[0] == MARKER_HIGH && registers[1] == MARKER_LOW;
  }

  private List<DiscoveredModel> walkModels(RegisterReader reader, int firstModelAddress) throws Exception {
    var models = new ArrayList<DiscoveredModel>();
    var occurrences = new HashMap<Integer, Integer>();
    int address = firstModelAddress;

    while (true) {
      if (models.size() >= MAX_MODELS || address + 2 > ADDRESS_SPACE) {
        throw new IOException("SunSpec model chain does not end before address " + address);
      }
      int[] header;
      try {
        header = reader.read(address, 2);
      } catch (Exception e) {
        if (models.isEmpty()) {
          throw e;
        }
        // some devices do not serve the end marker; keep the models found so far
        LOG.warn("Could not read SunSpec model header at address {}, ending discovery: {}", address, e.getMessage());
        break;
      }
      int id = header[0];
      int length = header[1];
      if (id == END_MARKER || (id == 0 && length == 0)) {
        break;
      }
      if (address + 2 + length > ADDRESS_SPACE) {
        throw new IOException(String.format(
            "SunSpec model %d at address %d has length %d, which exceeds the register space", id, address, length));
      }
      models.add(new DiscoveredModel(id, nextOccurrence(occurrences, id), address, length));
      address += 2 + length;
    }
    return models;
  }

  private static int nextOccurrence(Map<Integer, Integer> occurrences, int id) {
    return occurrences.merge(id, 1, Integer::sum);
  }
}
