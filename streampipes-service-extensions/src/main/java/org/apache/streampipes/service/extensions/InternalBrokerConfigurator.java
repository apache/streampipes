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

package org.apache.streampipes.service.extensions;

import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.messaging.internal.InternalBrokerSettingsResolver;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistrationResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Applies the internal broker defaults returned by core at registration.
 *
 * <p>The first registration configures the internal broker of this process. A re-registration
 * (e.g. after a NATS reconnect) that yields different effective settings cannot be applied to
 * running elements: the service then exits, so that it starts again with the new settings.</p>
 */
class InternalBrokerConfigurator {

  private static final Logger LOG = LoggerFactory.getLogger(InternalBrokerConfigurator.class);

  private final InternalBrokerSettingsResolver resolver;
  private final InternalBrokers brokers;
  private final Runnable exitProcess;

  InternalBrokerConfigurator() {
    this(new InternalBrokerSettingsResolver(Environments.getEnvironment()),
        InternalBrokers.INSTANCE,
        ServiceExit::exitAsync);
  }

  InternalBrokerConfigurator(InternalBrokerSettingsResolver resolver,
                             InternalBrokers brokers,
                             Runnable exitProcess) {
    this.resolver = resolver;
    this.brokers = brokers;
    this.exitProcess = exitProcess;
  }

  void apply(SpServiceRegistrationResponse response) {
    var settings = resolver.resolve(response == null ? null : response.getInternalBroker());
    switch (brokers.configure(resolver.createBroker(settings))) {
      case CONFIGURED -> LOG.info("Internal broker: protocol {}, endpoints {}",
          settings.protocolId(), settings.endpoints());
      case UNCHANGED -> LOG.debug("Internal broker configuration unchanged after registration");
      case CHANGED -> {
        var active = brokers.get().getSettings();
        LOG.error("Internal broker configuration changed after registration (active: protocol {}, endpoints {}; "
                + "now: protocol {}, endpoints {}). Exiting to restart with the new configuration.",
            active.protocolId(), active.endpoints(), settings.protocolId(), settings.endpoints());
        exitProcess.run();
      }
      default -> throw new IllegalStateException("Unknown configuration result");
    }
  }
}
