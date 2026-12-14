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
package org.apache.streampipes.service.core;

import org.apache.streampipes.audit.events.adapter.AdapterAuditRecorder;
import org.apache.streampipes.commons.environment.Environments;
import org.apache.streampipes.commons.prometheus.adapter.AdapterMetricsManager;
import org.apache.streampipes.connect.management.management.AdapterMasterManagement;
import org.apache.streampipes.connect.management.management.WorkerRestClient;
import org.apache.streampipes.connect.transformer.api.TransformationEngine;
import org.apache.streampipes.connect.transformer.api.TransformationEngines;
import org.apache.streampipes.connect.transformer.js.GraalJsScriptEngine;
import org.apache.streampipes.health.monitoring.ExtensionHealthCheck;
import org.apache.streampipes.health.monitoring.HealthCheck;
import org.apache.streampipes.health.monitoring.ResourceProvider;
import org.apache.streampipes.health.monitoring.ServiceHealthCheck;
import org.apache.streampipes.health.monitoring.ShutdownSignal;
import org.apache.streampipes.loadbalance.LoadManager;
import org.apache.streampipes.loadbalance.service.ExtensionsServiceReportExecutor;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestTargets;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequests;
import org.apache.streampipes.manager.health.CoreInitialInstallationProgress;
import org.apache.streampipes.manager.health.CoreServiceStatusManager;
import org.apache.streampipes.manager.pipeline.ExtensionsServiceLogExecutor;
import org.apache.streampipes.manager.setup.AutoInstallation;
import org.apache.streampipes.manager.setup.InstallationConfiguration;
import org.apache.streampipes.manager.setup.StreamPipesEnvChecker;
import org.apache.streampipes.manager.setup.tasks.ApplyDefaultRolesAndPrivilegesTask;
import org.apache.streampipes.messaging.SpProtocolManager;
import org.apache.streampipes.messaging.internal.InternalBrokerSettingsResolver;
import org.apache.streampipes.messaging.internal.InternalBrokers;
import org.apache.streampipes.messaging.kafka.SpKafkaProtocolFactory;
import org.apache.streampipes.messaging.mqtt.SpMqttProtocolFactory;
import org.apache.streampipes.messaging.nats.NatsInternalBrokerEndpoints;
import org.apache.streampipes.messaging.nats.SpNatsProtocolFactory;
import org.apache.streampipes.messaging.pulsar.SpPulsarProtocolFactory;
import org.apache.streampipes.model.configuration.SpCoreConfigurationStatus;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.resource.management.permission.SpPermissionEvaluator;
import org.apache.streampipes.service.base.BaseNetworkingConfig;
import org.apache.streampipes.service.base.StreamPipesPrometheusConfig;
import org.apache.streampipes.service.base.StreamPipesServiceBase;
import org.apache.streampipes.service.core.extensions.CoreExtensionTransportMode;
import org.apache.streampipes.service.core.extensions.ExtensionServiceRequestConfiguration;
import org.apache.streampipes.service.core.migrations.AvailableMigrations;
import org.apache.streampipes.service.core.migrations.Migration;
import org.apache.streampipes.service.core.migrations.MigrationsHandler;
import org.apache.streampipes.service.core.storage.CouchDbConfiguration;
import org.apache.streampipes.service.core.storage.StorageApiConfiguration;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.pipeline.ICompactPipelineTemplateStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.system.ICertificateStorage;
import org.apache.streampipes.storage.api.system.IExtensionsServiceStorage;
import org.apache.streampipes.storage.api.user.IPrivilegeStorage;
import org.apache.streampipes.storage.api.user.IRoleStorage;
import org.apache.streampipes.storage.couchdb.CouchDbStores;
import org.apache.streampipes.storage.couchdb.impl.user.UserStorage;
import org.apache.streampipes.storage.couchdb.utils.CouchDbViewGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

@Configuration
@EnableAutoConfiguration
@EnableScheduling
@Import({OpenApiConfiguration.class, StreamPipesPasswordEncoder.class,
    StreamPipesPrometheusConfig.class, WebSecurityConfig.class, WelcomePageController.class,
    CouchDbConfiguration.class, StorageApiConfiguration.class, ExtensionServiceRequestConfiguration.class, SpPermissionEvaluator.class,
    DatasetQueryConfiguration.class, PipelineManagementConfiguration.class,
    AuditConfiguration.class, EndpointResolutionConfiguration.class,
    TopologyConfiguration.class})
@ComponentScan({"org.apache.streampipes.rest.*", "org.apache.streampipes.service.core.oauth2",
    "org.apache.streampipes.service.core.scheduler"})
public class StreamPipesCoreApplication extends StreamPipesServiceBase {

  private static final Logger LOG =
      LoggerFactory.getLogger(StreamPipesCoreApplication.class.getCanonicalName());

  private static final Duration EXECUTOR_SHUTDOWN_TIMEOUT = Duration.ofSeconds(5);
  private static final Duration EXTENSION_DEREGISTRATION_POLL_INTERVAL = Duration.ofMillis(250);

  @Autowired
  protected ICertificateStorage certificateStorage;

  @Autowired
  private ICompactPipelineTemplateStorage pipelineTemplateStorage;

  @Autowired
  protected ExtensionServiceRequestManager extensionServiceRequestManager;

  @Autowired
  private WorkerRestClient workerRestClient;

  @Autowired
  protected SpResourceManager resourceManager;

  @Autowired
  protected IRoleStorage roleStorage;

  @Autowired
  protected IPrivilegeStorage privilegeStorage;

  @Autowired
  private IExtensionsServiceStorage extensionsServiceStorage;

  @Autowired
  private InstallationConfiguration installationConfiguration;

  @Autowired
  private CouchDbStores couchDbStores;

  @Autowired
  @Qualifier("adapterDescriptionStorage")
  private IAdapterStorage adapterDescriptionStorage;

  private ScheduledExecutorService postStartupExecutor;
  private ScheduledExecutorService healthCheckExecutor;
  private ScheduledExecutorService logCheckExecutor;

  public static void main(String[] args) {
    StreamPipesCoreApplication application = new StreamPipesCoreApplication();
    application.initialize(() -> List.of(
            new SpNatsProtocolFactory(),
            new SpKafkaProtocolFactory(),
            new SpMqttProtocolFactory(),
            new SpPulsarProtocolFactory()),
        List.of(
            GraalJsScriptEngine::new
        )
    );
  }

  public void initialize(SupportedProtocols supportedProtocols,
                         List<Supplier<TransformationEngine>> transformationEngines) {
    startStreamPipesService(StreamPipesCoreApplication.class, () -> {
      registerProtocols(supportedProtocols);
      configureInternalBroker();
      registerTransformationEngines(transformationEngines);
      return BaseNetworkingConfig.defaultResolution(8030);
    });
  }

  protected void registerTransformationEngines(List<Supplier<TransformationEngine>> transformationEngines) {
    transformationEngines.forEach(TransformationEngines.INSTANCE::registerEngine);
  }

  protected void registerProtocols(SupportedProtocols protocols) {
    protocols.getSupportedProtocols().forEach(SpProtocolManager.INSTANCE::register);
  }

  /**
   * Core selects the internal broker protocol of the deployment and uses its local endpoint
   * configuration. Extension services receive both as defaults when they register.
   */
  protected void configureInternalBroker() {
    var env = Environments.getEnvironment();
    var resolver = new InternalBrokerSettingsResolver(env);
    var settings = resolver.resolveLocal(env.getPrioritizedProtocol().getValueOrDefault());
    var transportMode = CoreExtensionTransportMode.from(env.getCoreExtensionTransportMode().getValueOrDefault());
    if (transportMode == CoreExtensionTransportMode.NATS
        && NatsInternalBrokerEndpoints.of(Optional.of(settings)).isEmpty()) {
      throw new IllegalStateException("Extension transport mode NATS requires NATS as the internal broker, "
          + "but SP_PRIORITIZED_PROTOCOL selects '" + settings.protocolId() + "'");
    }
    InternalBrokers.INSTANCE.configure(resolver.createBroker(settings));
    LOG.info("Internal broker: protocol {}, endpoints {}", settings.protocolId(), settings.endpoints());
  }

  @PostConstruct
  public void init() {
    ShutdownSignal.INSTANCE.reset();
    this.postStartupExecutor = Executors.newSingleThreadScheduledExecutor();
    this.logCheckExecutor = Executors.newSingleThreadScheduledExecutor();

    new StreamPipesEnvChecker(resourceManager.getCoreConfigurationStorage()).updateEnvironmentVariables();
    new CouchDbViewGenerator(couchDbStores.server()).createGenericDatabaseIfNotExists();
    var env = Environments.getEnvironment();

    ExtensionsServiceReportExecutor.setServiceReportFetcher(serviceRegistration -> {
      var target = ExtensionServiceRequestTargets.serviceLoad(serviceRegistration);
      var response = extensionServiceRequestManager.request(ExtensionServiceRequests.serviceLoad(target, resourceManager));

      if (!response.isSuccess()) {
        throw new IOException("Could not fetch load report from endpoint " + serviceRegistration.getServiceUrl()
            + " (status " + response.statusCode() + ")");
      }

      return response.responseBody();
    });

    if (env.getLoadManagerEnable().getValueOrDefault()) {
      LoadManager.initialize(resourceManager);
    }

    var coreConfigStorage = resourceManager.getCoreConfigurationStorage();
    var coreStatusManager = new CoreServiceStatusManager(coreConfigStorage);
    if (!isConfigured()) {
      CoreInitialInstallationProgress.INSTANCE.triggerInitiallyInstallingMode();
      doInitialSetup(env.getInitialWaitTimeBeforeInstallationInMillis().getValueOrDefault());
    } else {
      // Check needs to be present since core configuration is part of migration
      if (coreConfigStorage.exists()) {
        coreStatusManager.updateCoreStatus(SpCoreConfigurationStatus.MIGRATING);
      }
      new MigrationsHandler().performMigrations(getMigrations());
    }

    new ApplyDefaultRolesAndPrivilegesTask(roleStorage, privilegeStorage).execute();
    coreStatusManager.updateCoreStatus(SpCoreConfigurationStatus.READY);

    var healthCheckInterval = Duration.ofMillis(
        env.getHealthCheckIntervalInMillis().getValueOrDefault()
    );

    postStartupExecutor.schedule(new PostStartupTask(
            getPipelineStorage(),
            adapterDescriptionStorage,
            extensionsServiceStorage,
            extensionServiceRequestManager,
            workerRestClient,
            resourceManager,
            getRegisteredExtensionHealthChecks(),
            healthCheckInterval),
        env.getInitialHealthCheckDelayInMillis().getValueOrDefault(),
        TimeUnit.MILLISECONDS);

    scheduleHealthChecks(healthCheckInterval, List
        .of(new ServiceHealthCheck(
                extensionsServiceStorage,
                extensionServiceRequestManager,
                resourceManager),
            new ExtensionHealthCheck(
                new ResourceProvider(
                    resourceManager.managePipelines().getDb(),
                    resourceManager.manageAdapters().getDb(),
                    new AdapterMasterManagement(
                        resourceManager,
                        AdapterMetricsManager.INSTANCE.getAdapterMetrics(),
                        workerRestClient,
                        extensionsServiceStorage,
                        extensionServiceRequestManager,
                        new AdapterAuditRecorder(resourceManager.getAuditService())
                    )),
                extensionsServiceStorage,
                extensionServiceRequestManager,
                resourceManager,
                getRegisteredExtensionHealthChecks(),
                healthCheckInterval
            )));

    var logFetchInterval = env.getLogFetchIntervalInMillis().getValueOrDefault();
    LOG.info("Extensions logs will be fetched every {} seconds", TimeUnit.MILLISECONDS.toSeconds(logFetchInterval));
    logCheckExecutor.scheduleAtFixedRate(new ExtensionsServiceLogExecutor(
          extensionServiceRequestManager, resourceManager
        ),
        logFetchInterval, logFetchInterval,
        TimeUnit.MILLISECONDS);
  }

  private void scheduleHealthChecks(Duration healthCheckInterval, List<Runnable> checks) {
    this.healthCheckExecutor = Executors.newSingleThreadScheduledExecutor();
    checks.forEach(check -> {
      LOG.info("Health check {} configured with a delay of {} seconds between runs", check.getClass().getSimpleName(),
          healthCheckInterval.toSeconds());
      healthCheckExecutor.scheduleWithFixedDelay(check, healthCheckInterval.toMillis(),
          healthCheckInterval.toMillis(),
          TimeUnit.MILLISECONDS);
    });
  }

  protected List<Migration> getMigrations() {
    return new AvailableMigrations(couchDbStores, resourceManager, certificateStorage, pipelineTemplateStorage)
        .getAvailableMigrations();
  }

  protected List<HealthCheck> getRegisteredExtensionHealthChecks() {
    return List.of();
  }

  private boolean isConfigured() {
    return new UserStorage(couchDbStores).existsDatabase();
  }

  private void doInitialSetup(int initialSleepBeforeInstallation) {
    LOG.info("\n\n**********\n\nWelcome to Apache StreamPipes!\n\n**********\n\n");
    LOG.info("We will perform the initial setup, grab some coffee and cross your fingers ;-)...");
    LOG.info("Auto-setup will start in {} milliseconds to make sure all services are running...",
        initialSleepBeforeInstallation);
    try {
      TimeUnit.MILLISECONDS.sleep(initialSleepBeforeInstallation);
      LOG.info("Starting installation procedure");
      new AutoInstallation(
          extensionServiceRequestManager,
          resourceManager,
          installationConfiguration
      ).startAutoInstallation();
    } catch (InterruptedException e) {
      LOG.error("Ooops, something went wrong during the installation", e);
    }
  }

  /**
   * Runs at the very beginning of the context shutdown, before the web server and the
   * beans are torn down. Pipelines and adapters are intentionally left running on the
   * extension services: their state in storage stays "running", so a restarted core
   * re-attaches to them through {@link PostStartupTask} and the health checks, and a
   * core-only restart causes no processing gap. Extension services clean up their own
   * instances when they shut down.
   *
   * <p>While this listener runs, the web server still serves requests. The core uses that
   * window to let extension services that are stopping at the same time persist their
   * function state, see {@link #waitForExtensionServicesToDeregister()}.
   */
  @EventListener(ContextClosedEvent.class)
  public void onShutdownRequested() {
    LOG.info("Shutting down StreamPipes...");
    ShutdownSignal.INSTANCE.requestShutdown();
    LOG.info("Health checks and recovery tasks are disabled, running pipelines are left untouched");
    stopExecutors(Stream.of(postStartupExecutor, healthCheckExecutor, logCheckExecutor)
        .filter(Objects::nonNull)
        .toList());
    waitForExtensionServicesToDeregister();
  }

  /**
   * Extension services persist their function state through the core's REST API and
   * deregister afterwards. Waiting until all of them are gone, bounded by
   * {@code SP_SHUTDOWN_WAIT_FOR_EXTENSIONS_MS}, keeps that state from being lost when the
   * whole stack stops at once. A core-only restart pays the full timeout, since the
   * extension services stay registered. This is a stopgap until functions checkpoint
   * their state periodically.
   */
  private void waitForExtensionServicesToDeregister() {
    var timeout = Duration.ofMillis(
        Environments.getEnvironment().getShutdownWaitForExtensionsInMillis().getValueOrDefault());
    if (timeout.isZero() || timeout.isNegative()) {
      return;
    }
    var deadline = System.nanoTime() + timeout.toNanos();
    var registered = countRegisteredExtensionServices();
    if (registered == 0) {
      return;
    }
    LOG.info("Waiting up to {} ms for {} extension services to persist their state and deregister...",
        timeout.toMillis(), registered);
    while (registered > 0 && System.nanoTime() < deadline) {
      try {
        TimeUnit.MILLISECONDS.sleep(EXTENSION_DEREGISTRATION_POLL_INTERVAL.toMillis());
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return;
      }
      registered = countRegisteredExtensionServices();
    }
    if (registered > 0) {
      LOG.info("{} extension services are still registered, continuing shutdown", registered);
    } else {
      LOG.info("All extension services deregistered");
    }
  }

  private long countRegisteredExtensionServices() {
    try {
      return extensionsServiceStorage.findAll().size();
    } catch (RuntimeException e) {
      LOG.warn("Could not read registered extension services during shutdown: {}", e.getMessage());
      return 0;
    }
  }

  @PreDestroy
  public void onExit() {
    LOG.info("Thanks for using Apache StreamPipes - see you next time!");
  }

  /**
   * Interrupts the executors and waits for running tasks to finish, within one shared budget
   * of {@link #EXECUTOR_SHUTDOWN_TIMEOUT}. A health check that is already past its shutdown
   * guard may be in the middle of an HTTP request, which does not react to the interrupt, so
   * the wait keeps it from touching beans that are being destroyed. The checks consult
   * {@link ShutdownSignal} before every recovery side effect. Idle executors terminate at once.
   */
  private void stopExecutors(List<ScheduledExecutorService> executors) {
    var deadline = System.nanoTime() + EXECUTOR_SHUTDOWN_TIMEOUT.toNanos();
    executors.forEach(ScheduledExecutorService::shutdownNow);
    for (var executor : executors) {
      var remaining = deadline - System.nanoTime();
      try {
        if (remaining <= 0 || !executor.awaitTermination(remaining, TimeUnit.NANOSECONDS)) {
          LOG.warn("A scheduled task did not finish within {} seconds, continuing shutdown",
              EXECUTOR_SHUTDOWN_TIMEOUT.toSeconds());
          return;
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return;
      }
    }
  }

  private IPipelineStorage getPipelineStorage() {
    return resourceManager.managePipelines().getDb();
  }

  @Override
  protected String getHealthCheckPath() {
    return "/streampipes-backend/api/svchealth/" + AUTO_GENERATED_SERVICE_ID;
  }
}
