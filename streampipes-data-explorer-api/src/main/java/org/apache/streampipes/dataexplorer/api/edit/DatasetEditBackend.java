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

package org.apache.streampipes.dataexplorer.api.edit;

import org.apache.streampipes.model.dataset.DatasetMetadata;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Storage SPI for changing individual stored events. A storage that cannot address single events does not provide
 * an implementation. None of the operations is transactional; callers order them so that an interrupted sequence
 * never loses data.
 */
public interface DatasetEditBackend {

  /**
   * Names the properties that the storage holds in another role than the schema of the dataset says: a stored
   * identifying property that is not among the given dimensions, or one of the dimensions that is stored as a
   * plain value. Events of such a dataset cannot be addressed exactly, so a change can affect other events too.
   *
   * @param dimensions the dimension properties of the dataset according to its schema
   */
  List<String> identityConflicts(DatasetMetadata dataset, List<String> dimensions);

  /**
   * Returns those of the given keys that identify a stored event. Each key must carry every dimension property of
   * the dataset, with {@code null} for a dimension the event does not have.
   */
  Set<DatasetRowKey> existingRows(DatasetMetadata dataset, List<DatasetRowKey> keys);

  /**
   * Writes the given values to the events identified by the keys. Properties of an existing event that are not
   * part of the update keep their value. A key without a stored event creates one.
   */
  void upsertRows(DatasetMetadata dataset, List<DatasetRowUpdate> rows);

  /**
   * Removes exactly the events identified by the keys. Each key must carry every dimension property of the
   * dataset, with {@code null} for a dimension the event does not have.
   */
  void deleteRows(DatasetMetadata dataset, List<DatasetRowKey> keys);

  /**
   * Removes all events within the inclusive time range whose dimensions equal the given values. Dimensions that
   * are not listed are not restricted.
   */
  void deleteByDimensions(DatasetMetadata dataset,
                          Map<String, String> dimensions,
                          long startInclusive,
                          long endInclusive);
}
