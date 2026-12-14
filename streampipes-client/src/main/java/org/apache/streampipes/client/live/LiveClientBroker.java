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

package org.apache.streampipes.client.live;

import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokers;

final class LiveClientBroker {

  private LiveClientBroker() {
  }

  /**
   * The internal broker of this process: the one of the extension service the client runs in,
   * or the one set with
   * {@link org.apache.streampipes.client.api.config.IStreamPipesClientConfig#configureInternalBroker}.
   */
  static InternalBroker require() {
    return InternalBrokers.INSTANCE.current().orElseThrow(() -> new SpRuntimeException(
        "No internal broker is configured for the StreamPipes client. Configure it with "
            + "IStreamPipesClientConfig.configureInternalBroker(protocolId, endpoints) and add the "
            + "corresponding messaging module (streampipes-messaging-*) to the project dependencies."));
  }
}
