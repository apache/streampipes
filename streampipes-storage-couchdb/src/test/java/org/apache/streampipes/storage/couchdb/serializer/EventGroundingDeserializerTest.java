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

package org.apache.streampipes.storage.couchdb.serializer;

import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;
import org.apache.streampipes.model.grounding.WildcardTopicDefinition;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventGroundingDeserializerTest {

  private static final String LEGACY = """
      {"transportProtocols": [
        {"type": "org.apache.streampipes.model.grounding.NatsTransportProtocol",
         "properties": {"port": 4222, "brokerHostname": "nats", "elementId": "p1",
           "topicDefinition": {"type": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "properties": {"actualTopicName": "first"}}}},
        {"type": "org.apache.streampipes.model.grounding.KafkaTransportProtocol",
         "properties": {"kafkaPort": 9092, "brokerHostname": "kafka",
           "topicDefinition": {"type": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "properties": {"actualTopicName": "second"}}}}
      ]}""";

  private final com.google.gson.Gson gson = GsonSerializer.getGson();

  @Test
  void readsStoredLegacyGroundingAsTopicOfTheFirstProtocol() {
    var grounding = gson.fromJson(LEGACY, EventGrounding.class);

    assertEquals("first", grounding.getTopicDefinition().getActualTopicName());
  }

  @Test
  void writesAndReadsTopicOnlyGroundings() {
    var json = gson.toJson(new EventGrounding(new SimpleTopicDefinition("events")));
    var tree = JsonParser.parseString(json).getAsJsonObject();

    assertTrue(tree.has("topicDefinition"));
    assertFalse(tree.has("transportProtocols"));
    assertEquals("events", gson.fromJson(json, EventGrounding.class).getTopicDefinition().getActualTopicName());
  }

  @Test
  void keepsWildcardTopics() {
    var topic = new WildcardTopicDefinition("a.$x", new java.util.ArrayList<>());
    topic.setActualTopicName("a.b");

    var read = gson.fromJson(gson.toJson(new EventGrounding(topic)), EventGrounding.class);

    var wildcard = assertInstanceOf(WildcardTopicDefinition.class, read.getTopicDefinition());
    assertEquals("a.$x", wildcard.getWildcardTopicName());
    assertEquals("a.b", wildcard.getActualTopicName());
  }

  @Test
  void readsTheTopicOfProtocolsWhoseClassNoLongerExists() {
    var json = """
        {"transportProtocols": [
          {"type": "org.apache.streampipes.model.grounding.JmsTransportProtocol",
           "properties": {"port": 61616,
             "topicDefinition": {"type": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                                 "properties": {"actualTopicName": "removed-protocol"}}}}]}""";

    assertEquals("removed-protocol", gson.fromJson(json, EventGrounding.class).getTopicDefinition().getActualTopicName());
  }

  @Test
  void groundingWithoutTopicHasNone() {
    assertNull(gson.fromJson("{\"transportProtocols\": []}", EventGrounding.class).getTopicDefinition());
    assertNull(gson.fromJson("{}", EventGrounding.class).getTopicDefinition());
  }
}
