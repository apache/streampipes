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

package org.apache.streampipes.messaging.pulsar;

import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PulsarInternalBrokerConnectorTest {

  @Test
  void combinesEndpointsIntoOneServiceUrl() {
    var connector = new PulsarInternalBrokerConnector(new BrokerConnectionSettings("pulsar",
        List.of(URI.create("pulsar://pulsar-1:6650"), URI.create("pulsar://pulsar-2:6651"))));

    var protocol = connector.makeProtocol(new SimpleTopicDefinition("events"));

    assertEquals("pulsar://pulsar-1:6650,pulsar-2:6651", protocol.getBrokerHostname());
    assertEquals("events", protocol.getTopicDefinition().getActualTopicName());
  }
}
