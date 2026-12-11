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

package org.apache.streampipes.messaging.nats;

import org.apache.streampipes.commons.environment.Environment;
import org.apache.streampipes.messaging.internal.BrokerConnectionSettings;
import org.apache.streampipes.messaging.internal.InternalBroker;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.grounding.NatsTransportProtocol;

import io.nats.client.Options;

import java.net.URI;
import java.util.List;
import java.util.Optional;

/**
 * NATS servers and connection options of the internal broker. Used by the internal event bus
 * and by the NATS control plane between core and extension services, which has no NATS
 * configuration of its own and therefore requires NATS as the internal broker.
 */
public final class NatsInternalBrokerEndpoints {

  private NatsInternalBrokerEndpoints() {
  }

  /**
   * The endpoints of the internal broker, or empty if the internal broker is not NATS.
   */
  public static Optional<List<URI>> of(Optional<BrokerConnectionSettings> internalBroker) {
    return internalBroker
        .filter(settings -> NatsTransportProtocol.BROKER_ID.equals(settings.protocolId()))
        .map(BrokerConnectionSettings::endpoints);
  }

  /**
   * The endpoints of the internal broker of this process, or empty if it is not configured
   * or not NATS.
   */
  public static Optional<List<URI>> ofCurrentBroker() {
    return of(InternalBrokers.INSTANCE.current().map(InternalBroker::getSettings));
  }

  /**
   * The servers as a comma-separated NATS URL list.
   */
  public static String toUrlList(List<URI> servers) {
    return String.join(",", toUrls(servers));
  }

  /**
   * Connection options for the servers, reconnecting indefinitely.
   *
   * @param token the token to authenticate with, or {@code null}
   */
  public static Options.Builder optionsBuilder(List<URI> servers, String token) {
    var builder = new Options.Builder().servers(toUrls(servers)).maxReconnects(-1);
    if (token != null && !token.isBlank()) {
      builder.token(token);
    }
    return builder;
  }

  /**
   * The local {@code SP_NATS_TOKEN}, if set.
   */
  public static Optional<String> token(Environment environment) {
    var token = environment.getNatsToken().getValueOrDefault();
    return token == null || token.isBlank() ? Optional.empty() : Optional.of(token);
  }

  private static String[] toUrls(List<URI> servers) {
    return servers.stream().map(URI::toString).toArray(String[]::new);
  }
}
