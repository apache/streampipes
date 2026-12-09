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

import org.apache.streampipes.model.dataset.DatasetMetadata;
import org.apache.streampipes.storage.api.explorer.IDatasetMetadataStorage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatasetNameValidatorTest {

  private final IDatasetMetadataStorage storage = mock(IDatasetMetadataStorage.class);
  private final DatasetNameValidator validator = new DatasetNameValidator(storage);

  @ParameterizedTest
  @ValueSource(strings = {"machine", "Machine data 1", "a?b=\"c\"", "Füllstand (°C) #1", "a.b-c_d"})
  void acceptsFreeText(String name) {
    assertEquals(name, validator.validate(name));
  }

  @Test
  void trimsTheName() {
    assertEquals("machine data", validator.validate("  machine data \t"));
  }

  @Test
  void doesNotLimitTheLength() {
    var name = "a".repeat(5000);

    assertEquals(name, validator.validate(name));
  }

  @Test
  void rejectsMissingName() {
    assertRejected(null, DatasetNameValidator.BLANK_NAME);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "\t\n"})
  void rejectsBlankName(String name) {
    assertRejected(name, DatasetNameValidator.BLANK_NAME);
  }

  @ParameterizedTest
  @ValueSource(strings = {"a/b", "a\\b", "/", "\\"})
  void rejectsSlashAndBackslash(String name) {
    assertRejected(name, DatasetNameValidator.SLASH_IN_NAME);
  }

  @ParameterizedTest
  @ValueSource(strings = {"a\nb", "a\r\nb", "a\tb", "a\u0000b", "a\u007fb", "a\u0085b", "a b", "a b"})
  void rejectsControlCharactersAndLineBreaks(String name) {
    assertRejected(name, DatasetNameValidator.CONTROL_CHARACTER_IN_NAME);
  }

  @Test
  void rejectsNameThatIsTheIdOfAnExistingDataset() {
    when(storage.getElementById("dataset-id")).thenReturn(new DatasetMetadata());

    assertRejected(" dataset-id ", DatasetNameValidator.NAME_IS_DATASET_ID);
  }

  private void assertRejected(String name, String expectedMessage) {
    var exception = assertThrows(InvalidDatasetNameException.class, () -> validator.validate(name));
    assertEquals(expectedMessage, exception.getMessage());
  }
}
