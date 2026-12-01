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

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UniqueStorageNameTest {

  @Test
  void keepsUnusedCandidate() {
    assertEquals("temperature", UniqueStorageName.of("temperature", Set.of("pressure")));
  }

  @Test
  void keepsCandidateWhenNothingIsStored() {
    assertEquals("temperature", UniqueStorageName.of("temperature", List.of()));
  }

  @Test
  void appendsFirstSuffixWhenCandidateIsUsed() {
    assertEquals("temperature_2", UniqueStorageName.of("temperature", Set.of("temperature")));
  }

  @Test
  void skipsUsedSuffixes() {
    assertEquals(
        "temperature_4",
        UniqueStorageName.of("temperature", Set.of("temperature", "temperature_2", "temperature_3")));
  }

  @Test
  void reusesGapInSuffixes() {
    assertEquals("temperature_2", UniqueStorageName.of("temperature", Set.of("temperature", "temperature_3")));
  }

  @Test
  void comparesCaseSensitive() {
    assertEquals("Temperature", UniqueStorageName.of("Temperature", Set.of("temperature")));
  }
}
