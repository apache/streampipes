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

package org.apache.streampipes.manager.endpoint;

import org.apache.streampipes.manager.event.AdapterDeletedEvent;
import org.apache.streampipes.manager.event.AdapterSavedEvent;
import org.apache.streampipes.manager.event.ExtensionsServiceRegisteredEvent;
import org.apache.streampipes.manager.event.PipelineDeletedEvent;
import org.apache.streampipes.manager.event.PipelineSavedEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Runs endpoint resolution in the background, one task at a time.
 *
 * <p>Requests for the same resource that arrive while one is still queued are merged, so a burst of
 * saves causes one resolution. A request that arrives while the resource is being resolved is queued
 * again, so the latest configuration is always resolved.</p>
 */
public class EndpointResolutionDispatcher implements AutoCloseable {

  private static final Logger LOG = LoggerFactory.getLogger(EndpointResolutionDispatcher.class);

  /**
   * A service registers before it accepts requests, so its results are resolved again a little later.
   */
  static final Duration REGISTRATION_DELAY = Duration.ofSeconds(30);

  private final EndpointResolutionManager manager;
  private final ExecutorService executor;
  private final Runnable afterTask;
  private final Set<String> queued = ConcurrentHashMap.newKeySet();

  public EndpointResolutionDispatcher(EndpointResolutionManager manager) {
    this(manager, () -> {
    });
  }

  /**
   * @param afterTask runs after each resolution task, also a failed one, which may have stored some
   *                  results; e.g. to drop views built from the stored results
   */
  public EndpointResolutionDispatcher(EndpointResolutionManager manager, Runnable afterTask) {
    this(manager, Executors.newSingleThreadExecutor(runnable -> {
      var thread = new Thread(runnable, "endpoint-resolution");
      thread.setDaemon(true);
      return thread;
    }), afterTask);
  }

  public EndpointResolutionDispatcher(EndpointResolutionManager manager, ExecutorService executor) {
    this(manager, executor, () -> {
    });
  }

  public EndpointResolutionDispatcher(EndpointResolutionManager manager,
                                      ExecutorService executor,
                                      Runnable afterTask) {
    this.manager = manager;
    this.executor = executor;
    this.afterTask = afterTask;
  }

  /**
   * A newly registered service may bring resolvers its predecessor did not have: resolve the results
   * stored as unsupported again once the service is up.
   */
  @EventListener
  public void onExtensionsServiceRegistered(ExtensionsServiceRegisteredEvent event) {
    CompletableFuture
        .delayedExecutor(REGISTRATION_DELAY.toMillis(), TimeUnit.MILLISECONDS)
        .execute(this::recheckUnsupported);
  }

  public void recheckUnsupported() {
    submit("unsupported", () -> {
      var resolved = manager.resolveUnsupported();
      LOG.debug("Resolved {} unsupported endpoint results again", resolved);
    });
  }

  @EventListener
  public void onAdapterSaved(AdapterSavedEvent event) {
    adapterChanged(event.adapterId());
  }

  @EventListener
  public void onPipelineSaved(PipelineSavedEvent event) {
    pipelineChanged(event.pipelineId());
  }

  /**
   * The resolution task reads the adapter again and removes its result when it no longer exists.
   */
  @EventListener
  public void onAdapterDeleted(AdapterDeletedEvent event) {
    adapterChanged(event.adapterId());
  }

  /**
   * The resolution task reads the pipeline again and removes the results of its sinks when it no
   * longer exists.
   */
  @EventListener
  public void onPipelineDeleted(PipelineDeletedEvent event) {
    pipelineChanged(event.pipelineId());
  }

  public void adapterChanged(String adapterId) {
    submit("adapter:" + adapterId, () -> manager.resolveAdapter(adapterId, false));
  }

  public void pipelineChanged(String pipelineId) {
    submit("pipeline:" + pipelineId, () -> manager.resolvePipelineSinks(pipelineId, false));
  }

  public void refresh(String resourceId) {
    submit("refresh:" + resourceId, () -> manager.refreshResource(resourceId));
  }

  public void reconcile(boolean force) {
    submit("reconcile:" + force, () -> {
      var result = manager.reconcile(force);
      LOG.debug("Endpoint reconciliation: {} targets, {} resolved, {} removed",
          result.targets(), result.resolved(), result.removed());
    });
  }

  private void submit(String key, Runnable task) {
    if (key == null || !queued.add(key)) {
      return;
    }
    try {
      executor.execute(() -> {
        queued.remove(key);
        try {
          task.run();
        } catch (RuntimeException e) {
          LOG.warn("Endpoint resolution task {} failed", key, e);
        } finally {
          runAfterTask(key);
        }
      });
    } catch (RuntimeException e) {
      queued.remove(key);
      LOG.warn("Could not schedule endpoint resolution task {}", key, e);
    }
  }

  private void runAfterTask(String key) {
    try {
      afterTask.run();
    } catch (RuntimeException e) {
      LOG.warn("Follow-up of endpoint resolution task {} failed", key, e);
    }
  }

  @Override
  public void close() {
    executor.shutdownNow();
  }
}
