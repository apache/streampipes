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

package org.apache.streampipes.manager.pipeline.update;

import org.apache.streampipes.model.dataset.DatasetMetadata;

/**
 * A kind of stored object that refers to datasets by element ID and carries the dataset name as display text, for
 * example the dataset sinks of pipelines or the source configs of charts.
 */
public interface DatasetReferrer {

  /**
   * Rewrites every reference to the dataset: it is bound to the dataset ID and its dataset name is replaced by the
   * current one. A reference without an ID, or with the ID of a dataset that no longer exists, is matched by its
   * dataset name.
   */
  void updateDatasetReferences(DatasetMetadata dataset);

  /**
   * Replaces the dataset name of every reference that is bound to the ID of the dataset. References are never
   * matched by name, so one that only happens to carry the name of the dataset is left alone.
   */
  void updateBoundDatasetReferences(DatasetMetadata dataset);
}
