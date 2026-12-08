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

/**
 * Internal names of the SunSpec adapter's configuration parameters, as used in {@code strings.*}.
 */
public final class SunSpecLabels {

  public static final String HOST = "sunspec_host";
  public static final String PORT = "sunspec_port";
  public static final String UNIT_ID = "sunspec_unit_id";
  public static final String BASE_ADDRESS = "sunspec_base_address";
  public static final String POLLING_INTERVAL = "sunspec_polling_interval";
  public static final String MODELS = "sunspec_models";
  public static final String APPLY_SCALE_FACTORS = "sunspec_apply_scale_factors";
  public static final String ENUM_LABELS = "sunspec_enum_labels";

  private SunSpecLabels() {
  }
}
