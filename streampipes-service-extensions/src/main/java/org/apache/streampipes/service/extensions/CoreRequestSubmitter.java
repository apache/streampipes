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

import org.apache.streampipes.client.api.IStreamPipesClient;
import org.apache.streampipes.commons.exceptions.SpHttpErrorStatusCode;
import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistrationResponse;
import org.apache.streampipes.model.migration.ModelMigratorConfig;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public class CoreRequestSubmitter {

  private static final Logger LOG = LoggerFactory.getLogger(CoreRequestSubmitter.class);

  private static final int RETRY_INTERVAL_SECONDS = 3;
  private static final int HTTP_BAD_REQUEST = 400;

  private final InternalBrokerConfigurator brokerConfigurator;

  public CoreRequestSubmitter() {
    this(new InternalBrokerConfigurator());
  }

  /**
   * @param brokerConfigurator applies the internal broker defaults of each accepted registration
   */
  CoreRequestSubmitter(InternalBrokerConfigurator brokerConfigurator) {
    this.brokerConfigurator = brokerConfigurator;
  }

  public void submitRepeatedRequest(Supplier<Boolean> request,
                                    String successMessage,
                                    String failureMessage) {
    try {
      request.get();
      LOG.info(successMessage);
    } catch (SpRuntimeException e) {
      LOG.warn(
          failureMessage + " Trying again in {} seconds",
          RETRY_INTERVAL_SECONDS
      );
      try {
        TimeUnit.SECONDS.sleep(RETRY_INTERVAL_SECONDS);
        submitRepeatedRequest(request, successMessage, failureMessage);
      } catch (InterruptedException ex) {
        throw new RuntimeException(ex);
      }
    }
  }

  /**
   * Registers the service at core, retrying until core is reachable, and applies the
   * internal broker configuration from core's response.
   *
   * @throws IllegalStateException if core rejects the registration (no retry), or if the
   *                               internal broker configuration cannot be resolved
   */
  public SpServiceRegistrationResponse submitRegistrationRequest(IStreamPipesClient client,
                                                                 SpServiceRegistration serviceReg) {
    var response = new AtomicReference<SpServiceRegistrationResponse>();
    submitRepeatedRequest(
        () -> {
          try {
            response.set(client.adminApi().registerService(serviceReg));
          } catch (SpHttpErrorStatusCode e) {
            if (Integer.valueOf(HTTP_BAD_REQUEST).equals(e.getHttpStatusCode())) {
              // A rejected registration does not succeed by retrying.
              throw new IllegalStateException("Core rejected the registration of this service: " + e.getMessage(), e);
            }
            throw e;
          }
          return true;
        },
        "Successfully registered service at core.",
        String.format(
            "Could not register service at core at url %s",
            client.getConnectionConfig().getBaseUrl()
        ));
    brokerConfigurator.apply(response.get());
    return response.get();
  }

  /**
   * Sends the migration request, which is the readiness handshake: core starts routing work to
   * this service once it is accepted. If core does not accept it, the service registers again
   * and retries. Nothing is sent once the service is exiting, e.g. because a registration found
   * a changed internal broker configuration.
   */
  public void submitMigrationRequest(IStreamPipesClient client,
                                     List<ModelMigratorConfig> migrationConfigs,
                                     String serviceId,
                                     SpServiceRegistration serviceReg) {
    while (!ServiceExit.isExiting()) {
      try {
        client.adminApi().registerMigrations(migrationConfigs, serviceId);
        LOG.info("Successfully sent migration request");
        return;
      } catch (RuntimeException e) {
        LOG.warn("Core currently doesn't accept migration requests. Registering again.");
        submitRegistrationRequest(client, serviceReg);
      }
    }
    LOG.info("Service is exiting - not sending the migration request");
  }
}
