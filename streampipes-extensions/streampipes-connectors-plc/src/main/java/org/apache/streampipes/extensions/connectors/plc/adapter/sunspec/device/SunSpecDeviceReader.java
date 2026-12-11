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

import org.apache.streampipes.extensions.connectors.plc.adapter.sunspec.model.SunSpecModelRepository;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Discovers the supported models of a SunSpec device and reads them into one event.
 */
public class SunSpecDeviceReader {

  public static final String TIMESTAMP_FIELD = "timestamp";

  private final SunSpecModelRepository repository;
  private final SunSpecDiscovery discovery;
  private final SunSpecDecoder decoder;

  public SunSpecDeviceReader(SunSpecModelRepository repository,
                             boolean applyScaleFactors,
                             boolean includeEnumLabels) {
    this.repository = repository;
    this.discovery = new SunSpecDiscovery();
    this.decoder = new SunSpecDecoder(applyScaleFactors, includeEnumLabels);
  }

  /**
   * @return the models on the device that this adapter can decode, in register order
   */
  public List<DiscoveredModel> discoverSupportedModels(RegisterReader reader, Integer baseAddress) throws Exception {
    return discovery.discover(reader, baseAddress)
        .stream()
        .filter(m -> repository.supports(m.id()))
        .toList();
  }

  /**
   * @param supported    all supported models of the device, as {@link #discoverSupportedModels} returns them
   * @param selectedKeys {@link DiscoveredModel#key()}s to read; empty to read all
   * @return the models to read with the field prefix of each
   * @throws IOException if none of the selected models is on the device
   */
  public Map<DiscoveredModel, String> selectModels(List<DiscoveredModel> supported,
                                                   List<String> selectedKeys) throws IOException {
    var prefixes = assignPrefixes(supported);
    var selection = new LinkedHashMap<DiscoveredModel, String>();
    for (DiscoveredModel model : supported) {
      if (selectedKeys.isEmpty() || selectedKeys.contains(model.key())) {
        selection.put(model, prefixes.get(model));
      }
    }
    if (selection.isEmpty()) {
      throw new IOException(selectedKeys.isEmpty()
          ? "The device has no SunSpec model this adapter supports"
          : "None of the selected SunSpec models " + selectedKeys + " was found on the device");
    }
    return selection;
  }

  /**
   * Prefixes are assigned over all supported models of the device, so that a field keeps its name
   * whichever models are selected. A second model of the same kind gets a number, e.g. {@code meter2}.
   */
  static Map<DiscoveredModel, String> assignPrefixes(List<DiscoveredModel> supported) {
    var prefixes = new HashMap<DiscoveredModel, String>();
    var counts = new HashMap<String, Integer>();
    for (DiscoveredModel model : supported) {
      var base = SunSpecModelRepository.fieldPrefix(model.id(), null);
      int n = counts.merge(base, 1, Integer::sum);
      prefixes.put(model, n == 1 ? base : base + n);
    }
    return prefixes;
  }

  public Map<String, Object> read(RegisterReader reader, Map<DiscoveredModel, String> models) throws Exception {
    var event = new LinkedHashMap<String, Object>();
    event.put(TIMESTAMP_FIELD, System.currentTimeMillis());
    for (Map.Entry<DiscoveredModel, String> entry : models.entrySet()) {
      var model = entry.getKey();
      var definition = repository.find(model.id()).orElseThrow();
      var registers = reader.read(model.address(), model.registerCount());
      if (registers[0] != model.id() || registers[1] != model.length()) {
        throw new IOException(String.format(
            "Expected SunSpec model %d with length %d at address %d but found model %d with length %d;"
                + " the register map changed",
            model.id(), model.length(), model.address(), registers[0], registers[1]));
      }
      event.putAll(decoder.decode(definition, entry.getValue(), registers));
    }
    return event;
  }
}
