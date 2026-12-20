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

package org.apache.streampipes.messaging.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubscriptionIdsTest {

  @Test
  void derivesIdFromPipelineElementAndInput() {
    assertEquals("sp-pipeline1-element1-0", SubscriptionIds.forPipelineElementInput("pipeline1", "element1", 0));
  }

  @Test
  void isDeterministicAndDistinguishesInputs() {
    var first = SubscriptionIds.forPipelineElementInput("p", "e", 0);

    assertEquals(first, SubscriptionIds.forPipelineElementInput("p", "e", 0));
    assertNotEquals(first, SubscriptionIds.forPipelineElementInput("p", "e", 1));
  }

  @Test
  void escapesCharactersOutsideTheAllowedSet() {
    var id = SubscriptionIds.forPipelineElementInput("p 1", "sp:invocation:x_y", 2);

    assertEquals("sp-p_201-sp_3ainvocation_3ax_5fy-2", id);
  }

  @Test
  void idsDifferingOnlyInEscapedCharactersStayDistinct() {
    assertNotEquals(SubscriptionIds.forPipelineElementInput("p", "x:1", 0),
        SubscriptionIds.forPipelineElementInput("p", "x_1", 0));
    assertNotEquals(SubscriptionIds.forPipelineElementInput("a-b", "c", 0),
        SubscriptionIds.forPipelineElementInput("a", "b-c", 0));
  }

  @Test
  void omitsMissingPipelineId() {
    assertEquals("sp-element-0", SubscriptionIds.forPipelineElementInput(null, "element", 0));
  }

  @Test
  void boundsLengthAndKeepsLongIdsDistinct() {
    var longElement = "e".repeat(400);
    var first = SubscriptionIds.forPipelineElementInput("p", longElement + "a", 0);
    var second = SubscriptionIds.forPipelineElementInput("p", longElement + "b", 0);

    assertEquals(SubscriptionIds.MAX_LENGTH, first.length());
    assertNotEquals(first, second);
    assertTrue(first.startsWith("sp-p-eee"));
  }

  @Test
  void requiresElementId() {
    assertThrows(IllegalArgumentException.class, () -> SubscriptionIds.forPipelineElementInput("p", " ", 0));
  }
}
