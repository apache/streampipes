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

package org.apache.streampipes.model.grounding;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventGroundingJsonTest {

  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void writesTopicOnly() throws Exception {
    var json = mapper.readTree(mapper.writeValueAsString(new EventGrounding(new SimpleTopicDefinition("events"))));

    assertEquals(List.of("topicDefinition"), iterableToList(json.fieldNames()));
    assertEquals("events", json.get("topicDefinition").get("actualTopicName").asText());
  }

  @Test
  void readsLegacyTransportProtocolsAsTopicOfTheFirstProtocol() throws Exception {
    var json = """
        {"transportProtocols": [
          {"@class": "org.apache.streampipes.model.grounding.KafkaTransportProtocol",
           "brokerHostname": "kafka", "kafkaPort": 9092, "removedLegacyField": true,
           "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "actualTopicName": "first"}},
          {"@class": "org.apache.streampipes.model.grounding.NatsTransportProtocol",
           "brokerHostname": "nats", "port": 4222,
           "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "actualTopicName": "second"}}
        ]}""";

    var grounding = mapper.readValue(json, EventGrounding.class);

    assertEquals("first", grounding.getTopicDefinition().getActualTopicName());
    assertFalse(mapper.writeValueAsString(grounding).contains("transportProtocols"));
  }

  @Test
  void topicDefinitionWinsOverLegacyProtocolsInAnyOrder() throws Exception {
    var json = """
        {"transportProtocols": [
          {"@class": "org.apache.streampipes.model.grounding.NatsTransportProtocol",
           "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "actualTopicName": "legacy"}}],
         "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                             "actualTopicName": "current"}}""";

    assertEquals("current", mapper.readValue(json, EventGrounding.class).getTopicDefinition().getActualTopicName());
  }

  @Test
  void topicDefinitionWinsOverLegacyProtocols() throws Exception {
    var json = """
        {"topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                             "actualTopicName": "current"},
         "transportProtocols": [
          {"@class": "org.apache.streampipes.model.grounding.NatsTransportProtocol",
           "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "actualTopicName": "legacy"}}]}""";

    assertEquals("current", mapper.readValue(json, EventGrounding.class).getTopicDefinition().getActualTopicName());
  }

  @Test
  void keepsWildcardTopicsAndHandlesGroundingsWithoutTopic() throws Exception {
    var wildcard = """
        {"transportProtocols": [
          {"@class": "org.apache.streampipes.model.grounding.MqttTransportProtocol",
           "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.WildcardTopicDefinition",
                               "actualTopicName": "a.b", "wildcardTopicName": "a.$x"}}]}""";

    assertInstanceOf(WildcardTopicDefinition.class,
        mapper.readValue(wildcard, EventGrounding.class).getTopicDefinition());
    assertNull(mapper.readValue("{\"transportProtocols\": []}", EventGrounding.class).getTopicDefinition());
  }

  @Test
  void readsTheTopicOfProtocolsWhoseClassNoLongerExists() throws Exception {
    var json = """
        {"transportProtocols": [
          {"@class": "org.apache.streampipes.model.grounding.JmsTransportProtocol", "port": 61616},
          {"@class": "org.apache.streampipes.model.grounding.JmsTransportProtocol",
           "topicDefinition": {"@class": "org.apache.streampipes.model.grounding.SimpleTopicDefinition",
                               "actualTopicName": "removed-protocol"}}]}""";

    assertEquals("removed-protocol",
        mapper.readValue(json, EventGrounding.class).getTopicDefinition().getActualTopicName());
  }

  @Test
  void copyConstructorCopiesTheTopic() {
    var original = new EventGrounding(new SimpleTopicDefinition("events"));

    var copy = new EventGrounding(original);

    assertEquals("events", copy.getTopicDefinition().getActualTopicName());
    assertTrue(copy.getTopicDefinition() != original.getTopicDefinition());
  }

  private static List<String> iterableToList(java.util.Iterator<String> iterator) {
    var list = new java.util.ArrayList<String>();
    iterator.forEachRemaining(list::add);
    return list;
  }
}
