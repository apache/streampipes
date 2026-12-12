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

package org.apache.streampipes.dataexplorer.management;

import org.apache.streampipes.dataexplorer.api.MeasureNameRules;

/**
 * Class containing constants for supported time series storage implementations.
 * <p>
 * Supported time series storage implementations:
 * <ul>
 *     <li>{@link #INFLUX_DB}: Represents the InfluxDB time series storage implementation.</li>
 * </ul>
 */
public class SupportedDataExplorerStorages {
  public static final String INFLUX_DB = MeasureNameRules.INFLUX_DB;
  public static final String IOT_DB = MeasureNameRules.IOT_DB;
}
