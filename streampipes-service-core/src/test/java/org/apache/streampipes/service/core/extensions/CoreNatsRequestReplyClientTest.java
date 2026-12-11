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

package org.apache.streampipes.service.core.extensions;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreNatsRequestReplyClientTest {

  @Test
  void missingNatsInternalBrokerFailsRequestWithIoException() {
    var client = new CoreNatsRequestReplyClient(() -> {
      throw new IllegalStateException("the internal broker is not NATS");
    }, null, Duration.ofSeconds(1));

    var e = assertThrows(IOException.class, () -> client.request("subject", new byte[0]));
    assertTrue(e.getMessage().contains("the internal broker is not NATS"));
  }

  @Test
  void unreachableServersFailRequestWithIoException() throws IOException {
    int port;
    try (var socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    var client = new CoreNatsRequestReplyClient(
        () -> List.of(URI.create("nats://127.0.0.1:" + port)), null, Duration.ofSeconds(1));

    try {
      assertThrows(IOException.class, () -> client.request("subject", new byte[0]));
    } finally {
      client.close();
    }
  }
}
