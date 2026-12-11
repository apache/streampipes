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

package org.apache.streampipes.messaging.internal;

import org.apache.streampipes.commons.environment.Environment;

/**
 * Implemented by broker modules that can serve as the internal event broker of a deployment.
 */
public interface InternalBrokerSupport {

  /**
   * Canonical protocol id, as used in {@code SP_PRIORITIZED_PROTOCOL} and in service registration.
   */
  String getInternalBrokerProtocolId();

  /**
   * Reads the broker endpoint configuration of the local process.
   */
  LocalBrokerEndpoint readLocalEndpoint(Environment environment);

  /**
   * Creates the connector for the given effective settings. Credentials are read from the
   * local environment. Rejects settings this broker module cannot use.
   */
  InternalBrokerConnector makeConnector(BrokerConnectionSettings settings, Environment environment);
}
