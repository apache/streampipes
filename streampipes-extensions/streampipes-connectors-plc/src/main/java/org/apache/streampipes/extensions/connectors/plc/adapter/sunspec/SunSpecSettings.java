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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec;

import org.apache.streampipes.extensions.api.extractor.IStaticPropertyExtractor;

import java.util.List;
import java.util.Objects;

/**
 * The user configuration of the SunSpec adapter.
 *
 * @param baseAddress  address of the SunSpec marker, {@code null} to detect it
 * @param selectedKeys keys of the models to read, empty to read all supported models
 */
public record SunSpecSettings(String host,
                              int port,
                              int unitId,
                              Integer baseAddress,
                              int pollingIntervalMs,
                              List<String> selectedKeys,
                              boolean applyScaleFactors,
                              boolean includeEnumLabels) {

  public static final String AUTO_BASE_ADDRESS = "auto";
  public static final int MIN_POLLING_INTERVAL_MS = 100;

  /**
   * @throws IllegalArgumentException if a value is out of range, with a message for users
   */
  public SunSpecSettings {
    if (host == null || host.isBlank()) {
      throw new IllegalArgumentException("The host must not be empty");
    }
    if (port < 1 || port > 65535) {
      throw new IllegalArgumentException("The port must be between 1 and 65535, but is " + port);
    }
    if (unitId < 0 || unitId > 255) {
      throw new IllegalArgumentException("The unit ID must be between 0 and 255, but is " + unitId);
    }
  }

  /**
   * Reads the settings that are needed to connect, without the model selection, the polling
   * interval and the options. Used while the configuration is still being filled in.
   */
  public static SunSpecSettings connectionFrom(IStaticPropertyExtractor extractor) {
    return new SunSpecSettings(
        Objects.requireNonNullElse(extractor.singleValueParameter(SunSpecLabels.HOST, String.class), "").trim(),
        extractor.singleValueParameter(SunSpecLabels.PORT, Integer.class),
        extractor.singleValueParameter(SunSpecLabels.UNIT_ID, Integer.class),
        baseAddress(extractor.selectedSingleValueInternalName(SunSpecLabels.BASE_ADDRESS, String.class)),
        0,
        List.of(),
        true,
        false
    );
  }

  public static SunSpecSettings from(IStaticPropertyExtractor extractor) {
    var connection = connectionFrom(extractor);
    int pollingIntervalMs = extractor.singleValueParameter(SunSpecLabels.POLLING_INTERVAL, Integer.class);
    if (pollingIntervalMs < MIN_POLLING_INTERVAL_MS) {
      throw new IllegalArgumentException("The polling interval must be at least " + MIN_POLLING_INTERVAL_MS
          + " ms, but is " + pollingIntervalMs + " ms");
    }
    return new SunSpecSettings(
        connection.host(),
        connection.port(),
        connection.unitId(),
        connection.baseAddress(),
        pollingIntervalMs,
        extractor.selectedMultiValuesInternalNames(SunSpecLabels.MODELS, String.class),
        extractor.slideToggleValue(SunSpecLabels.APPLY_SCALE_FACTORS),
        extractor.slideToggleValue(SunSpecLabels.ENUM_LABELS)
    );
  }

  static Integer baseAddress(String selection) {
    return selection == null || AUTO_BASE_ADDRESS.equals(selection) ? null : Integer.valueOf(selection);
  }

  public String connectionString() {
    return "modbus-tcp:tcp://" + host + ":" + port + "?unit-identifier=" + unitId;
  }
}
