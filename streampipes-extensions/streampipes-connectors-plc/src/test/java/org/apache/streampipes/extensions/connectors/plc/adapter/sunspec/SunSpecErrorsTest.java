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

package org.apache.streampipes.extensions.connectors.plc.adapter.sunspec;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunSpecErrorsTest {

  @Test
  void shouldAppendTheRootCause() {
    var error = new IOException("Error acquiring lease for connection",
        new RuntimeException("wrapper", new ConnectException("Connection refused")));

    assertEquals("Error acquiring lease for connection (Connection refused)", SunSpecErrors.describe(error));
  }

  @Test
  void shouldNotRepeatACauseThatIsAlreadyInTheMessage() {
    var error = new IOException("Reading failed: Connection refused", new ConnectException("Connection refused"));

    assertEquals("Reading failed: Connection refused", SunSpecErrors.describe(error));
    assertEquals("No marker", SunSpecErrors.describe(new IOException("No marker")));
  }

  @Test
  void shouldStopOnACauseChainThatLoops() {
    var first = new IOException("first");
    var second = new IOException("second");
    first.initCause(second);
    second.initCause(first);

    assertTrue(SunSpecErrors.describe(first).startsWith("first"));
  }
}
