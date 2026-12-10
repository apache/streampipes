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

package org.apache.streampipes.dataexplorer.management.edit;

import java.util.List;

/**
 * What a replacement would change, without changing anything.
 *
 * @param matches                  number of events that would change
 * @param dimensionColumn          true if the column is a dimension, which moves events to another series
 * @param mergesIntoExistingValues true if a new dimension value already exists, so that events with the same
 *                                 timestamp would be merged into one
 * @param samples                  the first examples
 */
public record DatasetReplacePreview(long matches,
                                    boolean dimensionColumn,
                                    boolean mergesIntoExistingValues,
                                    List<DatasetReplaceSample> samples) {

  public DatasetReplacePreview {
    samples = List.copyOf(samples);
  }
}
