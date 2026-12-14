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
import org.apache.streampipes.dataformat.SpDataFormatDefinition;
import org.apache.streampipes.dataformat.SpDataFormatManager;
import org.apache.streampipes.messaging.EventConsumer;
import org.apache.streampipes.messaging.EventProducer;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.grounding.TopicDefinition;

public class PManager {

  /**
   * Consumer of the internal broker for the topic.
   */
  public static EventConsumer makeConsumer(TopicDefinition topic, String subscriptionId) {
    return InternalBrokers.INSTANCE.get().consumer(topic, subscriptionId);
  }

  /**
   * Producer of the internal broker for the topic.
   */
  public static EventProducer makeProducer(TopicDefinition topic) {
    return InternalBrokers.INSTANCE.get().producer(topic);
  }

  public static SpDataFormatDefinition getDataFormat() throws SpRuntimeException {
    return SpDataFormatManager.getFormatDefinition();
  }
}
