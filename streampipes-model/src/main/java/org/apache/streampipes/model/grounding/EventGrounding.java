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

import org.apache.streampipes.model.util.Cloner;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Binds a stream to a topic of the deployment's internal broker. The broker connection itself
 * is not part of the grounding: every service resolves it from its own configuration.
 */
public class EventGrounding {

  private static final long serialVersionUID = 3149070517282698799L;

  private static final String TOPIC_DEFINITION = "topicDefinition";
  private static final String LEGACY_TRANSPORT_PROTOCOLS = "transportProtocols";
  private static final ObjectMapper LEGACY_READER = new ObjectMapper()
      .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

  private TopicDefinition topicDefinition;

  public EventGrounding() {
    super();
  }

  public EventGrounding(TopicDefinition topicDefinition) {
    this();
    this.topicDefinition = topicDefinition;
  }

  public EventGrounding(EventGrounding other) {
    if (other.getTopicDefinition() != null) {
      this.topicDefinition = new Cloner().topicDefinition(other.getTopicDefinition());
    }
  }

  public TopicDefinition getTopicDefinition() {
    return topicDefinition;
  }

  public void setTopicDefinition(TopicDefinition topicDefinition) {
    this.topicDefinition = topicDefinition;
  }

  /**
   * Reads the legacy representation, in which each grounding listed transport protocols that
   * carried the topic together with a broker connection. Only the topic of the first protocol
   * that has one is kept, as the runtime only ever used the first protocol. The protocols
   * themselves are not read. Other unknown properties are ignored.
   */
  @JsonAnySetter
  void readLegacyProperty(String name, JsonNode value) {
    if (!LEGACY_TRANSPORT_PROTOCOLS.equals(name) || this.topicDefinition != null || !value.isArray()) {
      return;
    }
    for (JsonNode protocol : value) {
      var topic = protocol.get(TOPIC_DEFINITION);
      if (topic != null && !topic.isNull()) {
        this.topicDefinition = LEGACY_READER.convertValue(topic, TopicDefinition.class);
        return;
      }
    }
  }
}
