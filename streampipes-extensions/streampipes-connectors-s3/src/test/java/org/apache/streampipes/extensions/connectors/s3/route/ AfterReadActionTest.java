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

package org.apache.streampipes.extensions.connectors.s3.route;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AfterReadActionTest {

  @ParameterizedTest
  @EnumSource(AfterReadAction.class)
  void fromInternalIdRoundTripsEveryValue(AfterReadAction action) {
    assertSame(action, AfterReadAction.fromInternalId(action.internalId()));
  }

  @Test
  void internalIdsMatchTheIdsUsedInTheAdapterConfiguration() {
    // These ids are stored in saved adapter configurations and referenced in strings.en,
    // so changing one would break existing adapters.
    assertEquals("keep-in-memory", AfterReadAction.KEEP_IN_MEMORY.internalId());
    assertEquals("keep-persistent", AfterReadAction.KEEP_PERSISTENT.internalId());
    assertEquals("move", AfterReadAction.MOVE.internalId());
    assertEquals("delete", AfterReadAction.DELETE.internalId());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"unknown", "DELETE", "Move", " delete", "keep_persistent"})
  void fromInternalIdRejectsUnknownIds(String id) {
    var exception = assertThrows(IllegalArgumentException.class, () -> AfterReadAction.fromInternalId(id));
    assertTrue(exception.getMessage().contains(String.valueOf(id)));
  }

  @ParameterizedTest
  @EnumSource(value = AfterReadAction.class, names = {"KEEP_IN_MEMORY", "KEEP_PERSISTENT"})
  void keepActionsAreReadOnly(AfterReadAction action) {
    assertTrue(action.isReadOnly());
  }

  @ParameterizedTest
  @EnumSource(value = AfterReadAction.class, names = {"MOVE", "DELETE"})
  void moveAndDeleteAreNotReadOnly(AfterReadAction action) {
    assertFalse(action.isReadOnly());
  }
}