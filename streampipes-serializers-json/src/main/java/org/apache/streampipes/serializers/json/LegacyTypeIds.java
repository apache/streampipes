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

package org.apache.streampipes.serializers.json;

import java.util.Map;

/**
 * Type ids ({@code @class}) of model classes that have been renamed. Clients built against an earlier version and
 * export packages created by one still send the former id.
 */
public final class LegacyTypeIds {

  private static final Map<String, String> RENAMED_CLASSES = Map.of(
      // renamed in 0.99.0
      "org.apache.streampipes.model.datalake.DataLakeMeasure", "org.apache.streampipes.model.dataset.DatasetMetadata"
  );

  private LegacyTypeIds() {
  }

  /**
   * @return true if the type id is the former name of the given class
   */
  public static boolean isFormerNameOf(String typeId, Class<?> type) {
    return type.getName().equals(RENAMED_CLASSES.get(typeId));
  }
}
