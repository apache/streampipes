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

package org.apache.streampipes.wrapper.standalone.manager;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.model.grounding.TopicDefinition;
import org.apache.streampipes.wrapper.standalone.routing.StandaloneSpInputCollector;
import org.apache.streampipes.wrapper.standalone.routing.StandaloneSpOutputCollector;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ProtocolManager {

  private static final Logger LOG = LoggerFactory.getLogger(ProtocolManager.class);
  public static Map<String, StandaloneSpInputCollector> consumers = new ConcurrentHashMap<>();
  public static Map<String, StandaloneSpOutputCollector> producers = new ConcurrentHashMap<>();

  public static StandaloneSpInputCollector findInputCollector(TopicDefinition topic,
                                                              Boolean singletonEngine)
      throws SpRuntimeException {
    return findInputCollector(topic, singletonEngine, null);
  }

  /**
   * Returns the input collector of the topic, creating it if needed. Collectors are shared per
   * topic within this process; the subscription id of the element that creates the collector
   * applies to all elements sharing it.
   */
  public static StandaloneSpInputCollector findInputCollector(TopicDefinition topic,
                                                              Boolean singletonEngine,
                                                              String subscriptionId)
      throws SpRuntimeException {
    return consumers.computeIfAbsent(topicName(topic), key -> {
      var inputCollector = new StandaloneSpInputCollector(topic, singletonEngine, subscriptionId);
      LOG.debug("Adding new consumer to consumer map (size={}): {}", consumers.size(), key);
      return inputCollector;
    });
  }

  public static StandaloneSpOutputCollector findOutputCollector(TopicDefinition topic,
                                                                String resourceId)
      throws SpRuntimeException {
    return producers.computeIfAbsent(topicName(topic), key -> {
      var outputCollector = makeOutputCollector(topic, resourceId);
      LOG.debug("Adding new producer to producer map (size={}): {}",
          producers.size(),
          key);
      return outputCollector;
    });
  }

  public static StandaloneSpOutputCollector makeOutputCollector(TopicDefinition topic,
                                                                String resourceId)
      throws SpRuntimeException {
    return new StandaloneSpOutputCollector(topic, resourceId);
  }

  public static void removeInputCollector(TopicDefinition topic, StandaloneSpInputCollector expected) {
    consumers.remove(topicName(topic), expected);
  }

  public static void removeOutputCollector(TopicDefinition topic, StandaloneSpOutputCollector expected) {
    producers.remove(topicName(topic), expected);
  }

  private static String topicName(TopicDefinition topic) {
    return topic.getActualTopicName();
  }

}
