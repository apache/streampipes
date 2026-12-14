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
package org.apache.streampipes.dataexplorer.api;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * How each time-series storage turns a requested dataset name into the measure name it stores. The dataset sink
 * applies the rule when it registers a dataset; core applies the same rule to find the dataset a sink writes.
 */
public final class MeasureNameRules {

  public static final String INFLUX_DB = "influxdb";
  public static final String IOT_DB = "iotdb";

  private static final List<String> INFLUX_DB_FORBIDDEN_CHARS = List.of("/", "?", "=", "\"");

  // Anything but word characters and CJK characters, see the IoTDB path specification:
  // https://iotdb.apache.org/UserGuide/latest/Basic-Concept/Data-Model-and-Terminology.html#path
  private static final String IOT_DB_FORBIDDEN_PATTERN = "[^\\w\\u2E80-\\u9FFF]";

  private static final String REPLACEMENT = "_";

  private MeasureNameRules() {
  }

  public static String influxDb(String measureName) {
    return INFLUX_DB_FORBIDDEN_CHARS.stream()
        .reduce(measureName, (name, forbiddenChar) -> name.replace(forbiddenChar, REPLACEMENT));
  }

  public static String iotDb(String measureName) {
    return measureName.replaceAll(IOT_DB_FORBIDDEN_PATTERN, REPLACEMENT);
  }

  /**
   * @param storage the configured time-series storage ({@code SP_TS_STORAGE}); unknown values fall back to InfluxDB,
   *                the default, since the data explorer rejects them at startup anyway
   */
  public static UnaryOperator<String> forStorage(String storage) {
    return IOT_DB.equals(storage) ? MeasureNameRules::iotDb : MeasureNameRules::influxDb;
  }
}
