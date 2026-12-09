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

import java.util.Collection;

/**
 * Makes the storage name of a new dataset unique among the storage names that are already in use.
 */
public final class UniqueStorageName {

  private UniqueStorageName() {
  }

  /**
   * Returns the candidate if it is unused, otherwise the candidate with the first free suffix _2, _3, ...
   */
  public static String of(String candidate, Collection<String> usedStorageNames) {
    var storageName = candidate;
    for (int suffix = 2; usedStorageNames.contains(storageName); suffix++) {
      storageName = candidate + "_" + suffix;
    }
    return storageName;
  }
}
