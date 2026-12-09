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

package org.apache.streampipes.service.core.migrations.v100;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Rewrites the event groundings of a raw CouchDB document from the legacy shape
 * ({@code transportProtocols}, each protocol carrying a broker connection and the topic, and
 * {@code transportFormats}) to the topic-only shape ({@code topicDefinition}).
 *
 * <p>Groundings are found under every {@code eventGrounding} key, whatever the document type:
 * pipelines hold several of them in nested lists, adapters inside their storage envelope. The
 * topic is taken from the first protocol that has one, as the runtime only ever used the first
 * protocol. The stored representation of the topic definition is kept as it is.
 */
final class TopicOnlyEventGroundings {

  static final String EVENT_GROUNDING = "eventGrounding";
  static final String TOPIC_DEFINITION = "topicDefinition";
  static final String LEGACY_TRANSPORT_PROTOCOLS = "transportProtocols";
  static final String LEGACY_TRANSPORT_FORMATS = "transportFormats";
  private static final String ENVELOPE_PROPERTIES = "properties";

  private TopicOnlyEventGroundings() {
  }

  /**
   * Converts all legacy groundings in the document in place.
   *
   * @return whether the document changed
   */
  static boolean convert(Object node) {
    boolean changed = false;
    if (node instanceof Map<?, ?> map) {
      @SuppressWarnings("unchecked")
      var object = (Map<String, Object>) map;
      for (var entry : object.entrySet()) {
        if (EVENT_GROUNDING.equals(entry.getKey()) && isLegacyGrounding(entry.getValue())) {
          entry.setValue(toTopicOnly((Map<?, ?>) entry.getValue()));
          changed = true;
        } else {
          changed |= convert(entry.getValue());
        }
      }
    } else if (node instanceof List<?> list) {
      for (var item : list) {
        changed |= convert(item);
      }
    }
    return changed;
  }

  private static boolean isLegacyGrounding(Object grounding) {
    return grounding instanceof Map<?, ?> map && map.containsKey(LEGACY_TRANSPORT_PROTOCOLS);
  }

  private static Map<String, Object> toTopicOnly(Map<?, ?> legacyGrounding) {
    var grounding = new LinkedHashMap<String, Object>();
    legacyGrounding.forEach((key, value) -> {
      if (!LEGACY_TRANSPORT_PROTOCOLS.equals(key)
          && !LEGACY_TRANSPORT_FORMATS.equals(key)
          && !TOPIC_DEFINITION.equals(key)) {
        grounding.put((String) key, value);
      }
    });
    var topic = legacyGrounding.get(TOPIC_DEFINITION);
    if (topic == null && legacyGrounding.get(LEGACY_TRANSPORT_PROTOCOLS) instanceof List<?> protocols) {
      topic = protocols.stream()
          .map(TopicOnlyEventGroundings::topicOf)
          .filter(Objects::nonNull)
          .findFirst()
          .orElse(null);
    }
    if (topic != null) {
      grounding.put(TOPIC_DEFINITION, topic);
    }
    return grounding;
  }

  private static Object topicOf(Object protocol) {
    if (!(protocol instanceof Map<?, ?> map)) {
      return null;
    }
    // Stored protocols are wrapped in a {type, properties} envelope.
    if (map.get(ENVELOPE_PROPERTIES) instanceof Map<?, ?> properties) {
      return properties.get(TOPIC_DEFINITION);
    }
    return map.get(TOPIC_DEFINITION);
  }
}
