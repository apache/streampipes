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

package org.apache.streampipes.commons.parser;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DecimalStringsTest {

  @Test
  public void plainDecimalsAreAccepted() {
    for (var text : List.of("6", "-6", "6.5", "-6.5", ".5", "-.5", "3312476503")) {
      assertTrue(DecimalStrings.isPlainDecimal(text), text);
    }
  }

  @Test
  public void otherNumberNotationsStayText() {
    for (var text : List.of("+6", "6.", "1e5", "1E5", "0x1F", "12F", "12f", "12D", "12d", "12L",
        "3312476503F", "1.5f", " 6", "6 ", "NaN", "Infinity", "1_000", "1,5", "1.2.3", "--1")) {
      assertFalse(DecimalStrings.isPlainDecimal(text), text);
    }
  }

  @Test
  public void textWithoutDigitsIsRejected() {
    for (var text : List.of("", "-", ".", "-.", "abc")) {
      assertFalse(DecimalStrings.isPlainDecimal(text), text);
    }
    assertFalse(DecimalStrings.isPlainDecimal(null));
  }
}
