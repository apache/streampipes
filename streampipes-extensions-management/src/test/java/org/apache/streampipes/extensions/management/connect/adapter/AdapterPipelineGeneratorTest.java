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

package org.apache.streampipes.extensions.management.connect.adapter;

import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.NatsTransportProtocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdapterPipelineGeneratorTest {

  private final AdapterPipelineGenerator generator = new AdapterPipelineGenerator();

  @Test
  void groundingWithTopicIsValidWithoutBrokerHost() {
    var protocol = new NatsTransportProtocol(null, 0, "adapter-topic");

    assertTrue(generator.hasValidGrounding(adapter(protocol)));
  }

  @Test
  void groundingWithoutTopicIsInvalid() {
    assertFalse(generator.hasValidGrounding(adapter(new NatsTransportProtocol())));
    assertFalse(generator.hasValidGrounding(adapter(null)));
    assertFalse(generator.hasValidGrounding(new AdapterDescription()));
  }

  private static AdapterDescription adapter(NatsTransportProtocol protocol) {
    var adapter = new AdapterDescription();
    if (protocol != null) {
      var grounding = new EventGrounding();
      grounding.setTransportProtocol(protocol);
      adapter.setEventGrounding(grounding);
    }
    return adapter;
  }
}
