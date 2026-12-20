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
import org.apache.streampipes.model.grounding.TopicDefinition;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.lang.reflect.Type;

/**
 * Reads stored event groundings, including documents in the legacy shape that the topic-only
 * grounding migration has not converted yet ({@code transportProtocols} instead of
 * {@code topicDefinition}). Of a legacy grounding only the topic of the first protocol that has
 * one is read; the protocols themselves are not. Writing uses the default representation.
 */
public class EventGroundingDeserializer implements JsonDeserializer<EventGrounding> {

  static final String TOPIC_DEFINITION = "topicDefinition";
  static final String LEGACY_TRANSPORT_PROTOCOLS = "transportProtocols";
  private static final String ENVELOPE_PROPERTIES = "properties";

  @Override
  public EventGrounding deserialize(JsonElement json,
                                    Type typeOfT,
                                    JsonDeserializationContext context) throws JsonParseException {
    if (json == null || json.isJsonNull()) {
      return null;
    }
    var topic = findTopic(json.getAsJsonObject());
    if (topic == null) {
      return new EventGrounding();
    }
    TopicDefinition topicDefinition = context.deserialize(topic, TopicDefinition.class);
    return new EventGrounding(topicDefinition);
  }

  private JsonElement findTopic(JsonObject grounding) {
    var topic = grounding.get(TOPIC_DEFINITION);
    if (isPresent(topic)) {
      return topic;
    }
    var legacyProtocols = grounding.get(LEGACY_TRANSPORT_PROTOCOLS);
    if (legacyProtocols == null || !legacyProtocols.isJsonArray()) {
      return null;
    }
    for (JsonElement protocol : legacyProtocols.getAsJsonArray()) {
      // Stored protocols are wrapped in a {type, properties} envelope.
      var properties = protocol.isJsonObject() ? protocol.getAsJsonObject().get(ENVELOPE_PROPERTIES) : null;
      var legacyTopic = properties != null && properties.isJsonObject()
          ? properties.getAsJsonObject().get(TOPIC_DEFINITION)
          : null;
      if (isPresent(legacyTopic)) {
        return legacyTopic;
      }
    }
    return null;
  }

  private boolean isPresent(JsonElement element) {
    return element != null && !element.isJsonNull();
  }
}
