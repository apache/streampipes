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

package org.apache.streampipes.client.api.live;

import org.apache.streampipes.model.grounding.KafkaTransportProtocol;
import org.apache.streampipes.model.grounding.TransportProtocol;

/**
 * Overrides connection details of an event grounding before subscribing.
 *
 * @deprecated Event groundings will no longer contain connection details. Configure the
 * internal broker of the client instead, see
 * {@link org.apache.streampipes.client.api.config.IStreamPipesClientConfig#configureInternalBroker}.
 */
@Deprecated(since = "1.0.0")
public interface IBrokerConfigOverride {

  void overrideHostname(TransportProtocol protocol);

  void overridePort(TransportProtocol protocol);

  void overrideKafkaHostname(KafkaTransportProtocol protocol);
}
