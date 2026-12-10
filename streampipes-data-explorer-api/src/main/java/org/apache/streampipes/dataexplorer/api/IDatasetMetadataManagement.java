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

import org.apache.streampipes.model.dataset.DatasetMetadata;

import java.util.List;
import java.util.Optional;

public interface IDatasetMetadataManagement {

  List<DatasetMetadata> getAllMeasurements();

  DatasetMetadata getById(String elementId);

  Optional<DatasetMetadata> getExistingMeasureByName(String measureName);

  /**
   * Resolves an identifier provided by a caller: the element ID of a measure if one exists with it, otherwise the
   * current name of a measure. A name can never be the element ID of another measure, so this is unambiguous.
   */
  Optional<DatasetMetadata> resolve(String identifier);

  /**
   * Returns the stored measure the provided one refers to: by element ID if it carries one that exists, otherwise by
   * name. Names of new measures are trimmed, so a name that only differs by surrounding whitespace also matches.
   */
  Optional<DatasetMetadata> findExistingMeasure(DatasetMetadata measure);

  DatasetMetadata createOrUpdateMeasurement(DatasetMetadata measure,String principalSid);

  void deleteMeasurement(String elementId);

  /**
   * Updates the stored measure. Its name and storage name cannot be changed this way; the stored values are kept.
   */
  void updateMeasurement(DatasetMetadata measure);

  /**
   * Updates the stored measure like {@link #updateMeasurement(DatasetMetadata)}, and renames it first as in
   * {@link #rename(String, String)} if the given measure carries another name than the stored one.
   *
   * @return the measure as it is stored afterwards
   * @throws IllegalArgumentException with a message for the user if the measure does not exist or cannot be
   *                                  renamed, or if the new name breaks a naming rule or is used by another measure
   */
  DatasetMetadata renameAndUpdateMeasurement(DatasetMetadata measure);

  /**
   * Checks a name for a new measure and returns it trimmed.
   *
   * @throws IllegalArgumentException with a message for the user if the name breaks a naming rule or is already
   *                                  used by a measure
   */
  String validateNewName(String name);

  /**
   * Changes the name of a measure. Its element ID and storage name stay the same, so stored data is not touched.
   * Pipelines and charts that reference the measure keep referencing it; requests using the old name no longer
   * find it. Renaming to the current name does nothing.
   *
   * @return the renamed measure
   * @throws IllegalArgumentException with a message for the user if the measure does not exist or cannot be
   *                                  renamed, or if the new name breaks a naming rule or is used by another measure
   */
  DatasetMetadata rename(String elementId, String newName);

  /**
   * Changes the name and the description of a measure in one step and keeps everything else as stored. A value
   * that is {@code null} is left unchanged. The name is changed as in {@link #rename(String, String)}; the
   * description is trimmed, a blank description clears it.
   *
   * @return the measure as it is stored afterwards
   * @throws IllegalArgumentException with a message for the user if the measure does not exist or cannot be
   *                                  renamed, or if the new name breaks a naming rule or is used by another measure
   */
  DatasetMetadata updateDetails(String elementId, String newName, String description);
}
