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

package org.apache.streampipes.manager.matching;

import org.apache.streampipes.manager.util.TopicGenerator;
import org.apache.streampipes.model.SpDataStream;
import org.apache.streampipes.model.base.NamedStreamPipesEntity;
import org.apache.streampipes.model.grounding.EventGrounding;
import org.apache.streampipes.model.grounding.SimpleTopicDefinition;

/**
 * Builds the grounding of the stream a pipeline element emits: a data stream keeps its own
 * topic, any other element gets a new internal topic.
 */
public class GroundingBuilder {

  private final NamedStreamPipesEntity source;

  public GroundingBuilder(NamedStreamPipesEntity source) {
    this.source = source;
  }

  public EventGrounding getEventGrounding() {
    if (source instanceof SpDataStream stream) {
      return new EventGrounding(stream.getEventGrounding());
    }
    return new EventGrounding(new SimpleTopicDefinition(TopicGenerator.generateRandomTopic()));
  }
}
