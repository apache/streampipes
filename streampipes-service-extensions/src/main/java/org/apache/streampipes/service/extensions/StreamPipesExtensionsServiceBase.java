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

import org.apache.streampipes.client.StreamPipesClient;
import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.connect.transformer.api.TransformationEngine;
import org.apache.streampipes.connect.transformer.api.TransformationEngines;
import org.apache.streampipes.connect.transformer.js.GraalJsScriptEngine;
import org.apache.streampipes.extensions.api.limiter.SpRateLimiter;
import org.apache.streampipes.extensions.api.migration.IModelMigrator;
import org.apache.streampipes.extensions.management.client.StreamPipesClientResolver;
import org.apache.streampipes.extensions.management.init.DeclarersSingleton;
import org.apache.streampipes.extensions.management.model.SpServiceDefinition;
import org.apache.streampipes.extensions.management.monitoring.ServiceLoadDataReportGenerator;
import org.apache.streampipes.messaging.SpProtocolManager;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.messaging.nats.NatsInternalBrokerEndpoints;
import org.apache.streampipes.model.extensions.ExtensionItemDescription;
import org.apache.streampipes.model.extensions.configuration.ConfigItem;
import org.apache.streampipes.model.extensions.configuration.SpServiceConfiguration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTag;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceTagPrefix;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerTopics;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceTransportMode;
import org.apache.streampipes.nats.extensions.ExtensionBrokerOperationHandler;
import org.apache.streampipes.nats.extensions.ExtensionBrokerRequestReceiver;
import org.apache.streampipes.rest.shared.exception.SpRestExceptionHandler;
import org.apache.streampipes.rest.shared.serializer.JacksonConfiguration;
import org.apache.streampipes.service.base.BaseNetworkingConfig;
import org.apache.streampipes.service.base.StreamPipesPrometheusConfig;
import org.apache.streampipes.service.base.StreamPipesServiceBase;
import org.apache.streampipes.service.base.rest.ServiceHealthResource;
import org.apache.streampipes.service.extensions.function.StreamPipesFunctionHandler;
import org.apache.streampipes.service.extensions.security.WebSecurityConfig;
import org.apache.streampipes.svcdiscovery.api.model.DefaultSpServiceTypes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import jakarta.annotation.PreDestroy;

import java.net.URI;
import java.net.UnknownHostException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Configuration
@EnableAutoConfiguration
@Import({
    WebSecurityConfig.class,
    ServiceHealthResource.class,
    SpRestExceptionHandler.class,
    StreamPipesPrometheusConfig.class,
    JacksonConfiguration.class
})
@ComponentScan({"org.apache.streampipes.rest.extensions.*", "org.apache.streampipes.service.base.rest.*"})
public abstract class StreamPipesExtensionsServiceBase extends StreamPipesServiceBase {

  private static final Logger LOG = LoggerFactory.getLogger(StreamPipesExtensionsServiceBase.class);
  // Registration, re-registration (startup, readiness gate, NATS reconnect) and the readiness
  // handshake run on different threads; they must not interleave. One service per process.
  private static final Object REGISTRATION_LOCK = new Object();
  private ExtensionBrokerRequestReceiver extensionBrokerRequestReceiver;
  private ExtensionServiceTransportMode extensionTransportMode = ExtensionServiceTransportMode.HTTP;
  private volatile SpServiceRegistration currentServiceRegistration;
  private InternalBrokerReadinessGate brokerReadinessGate;
  private volatile boolean readinessHandshakeCompleted;

  public void init() {
    startService(this::provideServiceDefinition);
  }

  public void init(SpServiceDefinition serviceDef) {
    startService(() -> serviceDef);
  }

  private void startService(Supplier<SpServiceDefinition> serviceDefSupplier) {
    var serviceDefinition = new AtomicReference<SpServiceDefinition>();

    startStreamPipesService(this.getClass(), () -> {
      SpServiceDefinition serviceDef = serviceDefSupplier.get();
      serviceDefinition.set(serviceDef);
      BaseNetworkingConfig networkingConfig = BaseNetworkingConfig.defaultResolution(serviceDef.getDefaultPort());
      String serviceId = serviceDef.getServiceGroup() + "-" + AUTO_GENERATED_SERVICE_ID;
      serviceDef.setServiceId(serviceId);
      DeclarersSingleton.getInstance().populate(networkingConfig.getHost(), networkingConfig.getPort(), serviceDef);
      SpRateLimiter.INSTANCE.createRateLimiter();

      registerTransformationEngines(List.of(
          GraalJsScriptEngine::new
      ));

      registerExtensionsService(serviceDef, networkingConfig);
      return networkingConfig;
    });

    completeStartup(serviceDefinition.get());
    ServiceLoadDataReportGenerator.getInstance().initialize();
  }

  protected void registerTransformationEngines(List<Supplier<TransformationEngine>> transformationEngines) {
    transformationEngines.forEach(TransformationEngines.INSTANCE::registerEngine);
  }

  public void afterServiceRegistered(SpServiceDefinition serviceDef,
                                     SpServiceRegistration serviceReg) {
    completeReadinessHandshake(serviceDef, serviceReg);
    if (ServiceExit.isExiting()) {
      return;
    }

    // initialize all function instances
    StreamPipesFunctionHandler.INSTANCE.initializeFunctions(serviceDef.getServiceGroup());
  }

  public void startExtensionsService(Class<?> serviceClass,
                                     SpServiceDefinition serviceDef,
                                     BaseNetworkingConfig networkingConfig) throws UnknownHostException {
    this.startStreamPipesService(serviceClass, () -> {
      registerExtensionsService(serviceDef, networkingConfig);
      return networkingConfig;
    });

    completeStartup(serviceDef);
  }

  /**
   * Completes startup once the service is registered: waits for the internal broker, starts
   * the NATS control-plane receiver, then sends the readiness handshake with which core
   * starts routing work to this service. Exits the process if the service cannot run.
   */
  private void completeStartup(SpServiceDefinition serviceDef) {
    try {
      awaitInternalBroker();
      if (extensionTransportMode.supportsNats()) {
        startControlPlaneReceiver(
            serviceDef,
            currentServiceRegistration,
            extensionTransportMode,
            new ExtensionBrokerRequestReceiver(getAdditionalBrokerOperationHandlers()),
            NatsInternalBrokerEndpoints.ofCurrentBroker());
      }
    } catch (IllegalStateException e) {
      LOG.error("Extension service cannot start: {}", e.getMessage());
      ServiceExit.exitAsync();
      return;
    }
    this.afterServiceRegistered(serviceDef, this.currentServiceRegistration);
  }

  private void awaitInternalBroker() {
    var gate = this.brokerReadinessGate;
    if (gate != null && !gate.isOpen()) {
      LOG.info("Waiting for the internal broker before completing startup");
      gate.awaitOpen();
    }
  }

  private void registerExtensionsService(SpServiceDefinition serviceDef,
                                         BaseNetworkingConfig networkingConfig) {
    this.extensionTransportMode = ExtensionServiceTransportMode.from(
        Environments.getEnvironment().getExtensionTransportMode().getValueOrDefault()
    );
    LOG.info("Starting Extension Service in {} transport mode", extensionTransportMode);

    var extensions = new ExtensionItemProvider().getAllItemDescriptions();
    var req = SpServiceRegistration.from(
        DefaultSpServiceTypes.EXT,
        serviceDef.getServiceGroup(),
        serviceId(),
        networkingConfig.getHost(),
        networkingConfig.getPort(),
        getServiceTags(extensions),
        TransformationEngines.INSTANCE.getAvailableEngineMetadata(),
        getHealthCheckPath(),
        extensions);
    req.setSupportedProtocols(SpProtocolManager.INSTANCE.getInternalBrokerProtocolIds());

    this.currentServiceRegistration = req;

    LOG.info("Registering service {} with id {} at core", req.getSvcGroup(), req.getSvcId());
    registerService(req);
    // The control-plane receiver and the readiness handshake follow in completeStartup, once
    // the internal broker is reachable.
    startBrokerReadinessGate(serviceDef);

    this.registerConfigs(serviceDef.getServiceGroup(), serviceDef.getServiceName(), serviceDef.getKvConfigs());
  }

  private void registerService(SpServiceRegistration serviceRegistration) {
    synchronized (REGISTRATION_LOCK) {
      var client = new StreamPipesClientResolver().makeStreamPipesClientInstance();
      new CoreRequestSubmitter().submitRegistrationRequest(client, serviceRegistration);
    }
  }

  /**
   * Starts the NATS control-plane receiver on the NATS servers of the internal broker. The
   * registration already announces NATS transport. If the internal broker is not NATS or the
   * receiver cannot connect, a service that also accepts HTTP registers again without NATS
   * transport, and a NATS-only service deregisters and fails to start.
   *
   * @param servers the NATS servers of the internal broker; empty if the internal broker is not NATS
   */
  void startControlPlaneReceiver(SpServiceDefinition serviceDef,
                                 SpServiceRegistration registration,
                                 ExtensionServiceTransportMode mode,
                                 ExtensionBrokerRequestReceiver receiver,
                                 Optional<List<URI>> servers) {
    String failure;
    if (servers.isEmpty()) {
      failure = "NATS transport requires NATS as the internal broker of the deployment";
    } else {
      this.extensionBrokerRequestReceiver = receiver;
      var started = receiver.start(
          registration.getSvcId(),
          Environments.getEnvironment()
              .getExtensionRequestTopicPrefix()
              .getValueOrReturn(ExtensionServiceBrokerTopics.DEFAULT_REQUEST_TOPIC_PREFIX),
          servers.get(),
          () -> onNatsReconnect(serviceDef));
      if (started) {
        return;
      }
      failure = "The NATS control-plane receiver could not connect to " + servers.get();
    }
    if (!mode.supportsHttp()) {
      try {
        deregisterService(registration.getSvcId());
      } catch (RuntimeException e) {
        LOG.warn("Could not deregister service {} after the NATS receiver failed to start", registration.getSvcId(), e);
      }
      throw new IllegalStateException(failure + " (transport mode " + mode + ")");
    }
    LOG.warn("{} - registering again for HTTP requests only", failure);
    registration.getTags().removeIf(ExtensionServiceBrokerTopics::isNatsTransportTag);
    registerService(registration);
  }

  private synchronized void startBrokerReadinessGate(SpServiceDefinition serviceDef) {
    if (brokerReadinessGate != null) {
      return;
    }
    InternalBrokers.INSTANCE.current()
        .flatMap(broker -> InternalBrokerReadinessGate.start(broker, () -> onBrokerReachableAgain(serviceDef)))
        .ifPresent(gate -> this.brokerReadinessGate = gate);
  }

  private void onBrokerReachableAgain(SpServiceDefinition serviceDef) {
    var registration = this.currentServiceRegistration;
    if (registration == null) {
      return;
    }
    // Core may have removed this service while it was not ready.
    LOG.info("Internal broker reachable - refreshing service registration for {}", registration.getSvcId());
    refreshServiceRegistration(serviceDef, registration);
  }

  private void onNatsReconnect(SpServiceDefinition serviceDef) {
    var registration = this.currentServiceRegistration;
    if (registration == null) {
      LOG.warn("NATS reconnect detected but service registration is not available yet");
      return;
    }

    try {
      LOG.info("NATS reconnect detected - refreshing service registration for {}", registration.getSvcId());
      refreshServiceRegistration(serviceDef, registration);
    } catch (Exception e) {
      LOG.warn("Could not refresh service registration after NATS reconnect", e);
    }
  }

  /**
   * Registers the service again. Registration resets readiness at core, so once startup has
   * completed the readiness handshake, it is sent again; function instances that are already
   * running are not initialized again. Before that, startup sends the handshake itself. If the
   * registration found a changed internal broker configuration, the service is exiting and the
   * handshake is not sent.
   */
  void refreshServiceRegistration(SpServiceDefinition serviceDef, SpServiceRegistration registration) {
    synchronized (REGISTRATION_LOCK) {
      registerService(registration);
      if (readinessHandshakeCompleted && !ServiceExit.isExiting()) {
        registerMigrations(serviceDef, registration);
      }
    }
  }

  void completeReadinessHandshake(SpServiceDefinition serviceDef, SpServiceRegistration registration) {
    synchronized (REGISTRATION_LOCK) {
      registerMigrations(serviceDef, registration);
      readinessHandshakeCompleted = true;
    }
  }

  private void registerMigrations(SpServiceDefinition serviceDef, SpServiceRegistration registration) {
    var client = new StreamPipesClientResolver().makeStreamPipesClientInstance();
    var migrationConfigs = serviceDef.getMigrators().stream().map(IModelMigrator::config).toList();
    new CoreRequestSubmitter().submitMigrationRequest(client, migrationConfigs, registration.getSvcId(), registration);
  }

  protected Set<SpServiceTag> getServiceTags(Set<ExtensionItemDescription> extensions) {
    Set<SpServiceTag> tags = new HashSet<>();
    if (DeclarersSingleton.getInstance().getServiceDefinition() != null) {
      tags.add(SpServiceTag.create(SpServiceTagPrefix.SP_GROUP,
          DeclarersSingleton.getInstance().getServiceDefinition().getServiceGroup()));
    }
    tags.addAll(getExtensionsServiceTags(extensions));
    tags.addAll(getTransportServiceTags());
    tags.addAll(new CustomServiceTagResolver(Environments.getEnvironment()).getCustomServiceTags());
    return tags;
  }

  private Set<SpServiceTag> getTransportServiceTags() {
    Set<SpServiceTag> tags = new HashSet<>();

    if (extensionTransportMode.supportsHttp()) {
      tags.add(SpServiceTag.create(SpServiceTagPrefix.CUSTOM, ExtensionServiceBrokerTopics.TRANSPORT_TAG_HTTP));
    }

    if (extensionTransportMode.supportsNats()) {
      tags.add(SpServiceTag.create(SpServiceTagPrefix.CUSTOM, ExtensionServiceBrokerTopics.TRANSPORT_TAG_NATS));
    }

    return tags;
  }

  protected void deregisterService(String serviceId) {
    LOG.info("Deregistering service (id={})...", serviceId);
    StreamPipesClient client = new StreamPipesClientResolver().makeStreamPipesClientInstance();
    client.adminApi().deregisterService(serviceId);
  }

  protected Set<SpServiceTag> getExtensionsServiceTags(Set<ExtensionItemDescription> extensions) {
    return extensions
        .stream()
        .map(e -> SpServiceTag.create(e.getServiceTagPrefix(), e.getAppId()))
        .collect(Collectors.toSet());
  }

  private void registerConfigs(String serviceGroup,
                               String serviceName,
                               List<ConfigItem> configs) {
    LOG.info("Registering {} service configs for service {}", configs.size(), serviceGroup);
    StreamPipesClient client = new StreamPipesClientResolver().makeStreamPipesClientInstance();
    var serviceConfiguration = new SpServiceConfiguration(serviceGroup, serviceName, configs);
    client.adminApi().registerServiceConfiguration(serviceConfiguration);
  }

  /**
   * The web server is already stopped when this runs, and the broker receiver is closed
   * first, so no further requests from the core can arrive. Running pipeline elements,
   * adapters and functions are therefore stopped locally. The core keeps their state as
   * running and re-attaches once this service registers again.
   */
  @PreDestroy
  public void onExit() {
    stopBrokerReadinessGate();
    if (extensionBrokerRequestReceiver != null) {
      extensionBrokerRequestReceiver.stop();
    }
    List<ExtensionServiceShutdownHook> additionalHooks;
    try {
      additionalHooks = getAdditionalShutdownHooks();
    } catch (RuntimeException e) {
      LOG.warn("Could not collect additional shutdown hooks, continuing without them", e);
      additionalHooks = List.of();
    }
    new ExtensionsServiceShutdownHandler(additionalHooks).onShutdown();
    ServiceLoadDataReportGenerator.getInstance().shutdown();
    try {
      deregisterService(DeclarersSingleton.getInstance().getServiceId());
    } catch (RuntimeException e) {
      LOG.warn("Could not deregister service at core (core might already be down): {}", e.getMessage());
    }
  }

  private synchronized void stopBrokerReadinessGate() {
    if (brokerReadinessGate != null) {
      brokerReadinessGate.close();
      brokerReadinessGate = null;
    }
  }

  public String serviceId() {
    return DeclarersSingleton.getInstance().getServiceId();
  }

  protected List<ExtensionBrokerOperationHandler> getAdditionalBrokerOperationHandlers() {
    return List.of();
  }

  /**
   * Override to stop instances this service runs outside the standard pipeline element,
   * adapter and function registries. Hooks run after those registries are cleaned up.
   */
  protected List<ExtensionServiceShutdownHook> getAdditionalShutdownHooks() {
    return List.of();
  }

  public abstract SpServiceDefinition provideServiceDefinition();

}
