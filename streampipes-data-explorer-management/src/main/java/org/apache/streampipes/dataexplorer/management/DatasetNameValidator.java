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

import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

/**
 * Rules for the name of a dataset that is created or renamed. Names are free text; existing datasets are never
 * validated again.
 */
public class DatasetNameValidator {

  public static final String BLANK_NAME = "The dataset name must not be empty.";
  public static final String SLASH_IN_NAME = "The dataset name must not contain '/' or '\\'.";
  public static final String CONTROL_CHARACTER_IN_NAME =
      "The dataset name must not contain line breaks, tabs or other control characters.";
  public static final String NAME_IS_DATASET_ID = "The dataset name must not be the ID of an existing dataset.";
  public static final String NAME_ALREADY_EXISTS = "A dataset with the name '%s' already exists.";

  private final IDatasetMetadataStorage datasetStorage;

  public DatasetNameValidator(IDatasetMetadataStorage datasetStorage) {
    this.datasetStorage = datasetStorage;
  }

  /**
   * Returns the trimmed name.
   *
   * @throws InvalidDatasetNameException if the name breaks a rule
   */
  public String validate(String name) {
    if (name == null || name.isBlank()) {
      throw new InvalidDatasetNameException(BLANK_NAME);
    }
    var trimmedName = name.strip();
    if (trimmedName.contains("/") || trimmedName.contains("\\")) {
      throw new InvalidDatasetNameException(SLASH_IN_NAME);
    }
    if (trimmedName.codePoints().anyMatch(DatasetNameValidator::isControlCharacter)) {
      throw new InvalidDatasetNameException(CONTROL_CHARACTER_IN_NAME);
    }
    if (datasetStorage.getElementById(trimmedName) != null) {
      throw new InvalidDatasetNameException(NAME_IS_DATASET_ID);
    }
    return trimmedName;
  }

  public static InvalidDatasetNameException nameAlreadyExists(String name) {
    return new InvalidDatasetNameException(NAME_ALREADY_EXISTS.formatted(name));
  }

  private static boolean isControlCharacter(int codePoint) {
    var type = Character.getType(codePoint);
    return type == Character.CONTROL || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR;
  }
}
