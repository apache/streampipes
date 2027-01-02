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

import org.apache.streampipes.commons.exceptions.NoServiceEndpointsAvailableException;
import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.manager.api.extensions.IExtensionsServiceEndpointGenerator;
import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionStatus;
import org.apache.streampipes.storage.api.connect.IAdapterStorage;
import org.apache.streampipes.storage.api.pipeline.IPipelineStorage;
import org.apache.streampipes.storage.api.topology.IEndpointResolutionStorage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resolves and stores the external endpoints of adapters and pipeline sinks.
 *
 * <p>Asks the extension service that provides the connector (see {@code SupportsEndpointResolution})
 * and stores one {@link EndpointResolutionResult} per adapter and per sink, with the endpoints exactly
 * as the extension service returned them. A resource is only resolved again when it was written since
 * (different CouchDB revision), its connector version changed, or the previous attempt failed.
 * Connectors without resolver are stored as unsupported, without endpoints.</p>
 *
 * <p>The configuration is sent as stored: secret values stay encrypted, and resolvers cannot read
 * secrets on the extension side.</p>
 *
 * <p>Not thread-safe; callers serialize access (see {@link EndpointResolutionDispatcher}).</p>
 */
public class EndpointResolutionManager {

  private static final Logger LOG = LoggerFactory.getLogger(EndpointResolutionManager.class);

  private final IEndpointResolutionStorage resultStorage;
  private final IAdapterStorage adapterStorage;
  private final IPipelineStorage pipelineStorage;
  private final IExtensionsServiceEndpointGenerator serviceSelector;
  private final EndpointResolutionClient client;
  private final Clock clock;

  public EndpointResolutionManager(IEndpointResolutionStorage resultStorage,
                                   IAdapterStorage adapterStorage,
                                   IPipelineStorage pipelineStorage,
                                   IExtensionsServiceEndpointGenerator serviceSelector,
                                   EndpointResolutionClient client,
                                   Clock clock) {
    this.resultStorage = resultStorage;
    this.adapterStorage = adapterStorage;
    this.pipelineStorage = pipelineStorage;
    this.serviceSelector = serviceSelector;
    this.client = client;
    this.clock = clock;
  }

  public List<EndpointResolutionResult> findAll() {
    return resultStorage.findAll();
  }

  /**
   * Resolves the endpoints of one adapter, or removes its result if the adapter no longer exists.
   *
   * @param force resolve even if the stored result is current
   */
  public void resolveAdapter(String adapterId, boolean force) {
    var key = EndpointResolutionResult.adapterKey(adapterId);
    var adapter = adapterStorage.getElementById(adapterId);
    var previous = resultStorage.getElementById(key);
    if (adapter == null) {
      deleteIfPresent(previous);
      return;
    }
    resolveIfNeeded(EndpointResolutionTarget.forAdapter(adapter), previous, force);
  }

  /**
   * Resolves the endpoints of all sinks of one pipeline and removes results of sinks that no longer exist.
   *
   * @param force resolve even if the stored results are current
   */
  public void resolvePipelineSinks(String pipelineId, boolean force) {
    var pipeline = pipelineStorage.getElementById(pipelineId);
    // A pipeline id may itself contain ':', so the prefix can match other pipelines too.
    var previousResults = resultStorage.findByIdPrefix(EndpointResolutionResult.sinkKeyPrefix(pipelineId)).stream()
        .filter(result -> result.getResourceType() == EndpointResolutionModelType.DATA_SINK)
        .filter(result -> Objects.equals(result.getResourceId(), pipelineId))
        .collect(Collectors.toMap(EndpointResolutionResult::getElementId, Function.identity()));

    if (pipeline != null) {
      for (var target : sinkTargets(pipeline)) {
        resolveIfNeeded(target, previousResults.remove(target.key()), force);
      }
    }
    previousResults.values().forEach(this::deleteIfPresent);
  }

  /**
   * Resolves a resource by id, which can be an adapter or a pipeline.
   */
  public void refreshResource(String resourceId) {
    if (adapterStorage.getElementById(resourceId) != null) {
      resolveAdapter(resourceId, true);
    } else {
      resolvePipelineSinks(resourceId, true);
    }
  }

  /**
   * Brings all stored results in line with the current adapters and pipelines: resolves missing,
   * changed and failed results, and removes results whose adapter or sink no longer exists.
   *
   * @param force resolve every adapter and sink, even if its stored result is current
   */
  public ReconciliationResult reconcile(boolean force) {
    Map<String, EndpointResolutionResult> previousResults = new HashMap<>();
    resultStorage.findAll().forEach(result -> previousResults.put(result.getElementId(), result));

    var targets = new ArrayList<EndpointResolutionTarget>();
    adapterStorage.findAll().forEach(adapter -> targets.add(EndpointResolutionTarget.forAdapter(adapter)));
    pipelineStorage.findAll().forEach(pipeline -> targets.addAll(sinkTargets(pipeline)));

    var resolved = 0;
    Set<String> seen = new HashSet<>();
    for (var target : targets) {
      if (!seen.add(target.key())) {
        continue;
      }
      if (resolveIfNeeded(target, previousResults.remove(target.key()), force)) {
        resolved++;
      }
    }

    previousResults.values().forEach(this::deleteIfPresent);
    return new ReconciliationResult(seen.size(), resolved, previousResults.size());
  }

  /**
   * Resolves the results stored as unsupported again, e.g. after an extensions service registered,
   * which may bring a resolver its predecessor did not have. Results are otherwise resolved only
   * when their adapter or pipeline changes, so these would stay unsupported. Results whose adapter
   * or sink no longer exists are removed.
   *
   * @return the number of results resolved again
   */
  public int resolveUnsupported() {
    var resolved = 0;
    for (var result : resultStorage.findAll()) {
      if (result.getStatus() != EndpointResolutionStatus.UNSUPPORTED) {
        continue;
      }
      var target = currentTarget(result);
      if (target.isEmpty()) {
        deleteIfPresent(result);
      } else if (resolveIfNeeded(target.get(), result, true)) {
        resolved++;
      }
    }
    return resolved;
  }

  /**
   * The adapter or sink a stored result belongs to, as it is stored now.
   */
  private Optional<EndpointResolutionTarget> currentTarget(EndpointResolutionResult result) {
    if (result.getResourceType() == EndpointResolutionModelType.ADAPTER) {
      return Optional.ofNullable(adapterStorage.getElementById(result.getResourceId()))
          .map(EndpointResolutionTarget::forAdapter);
    }
    return Optional.ofNullable(pipelineStorage.getElementById(result.getResourceId()))
        .flatMap(pipeline -> sinkTargets(pipeline).stream()
            .filter(target -> target.key().equals(result.getElementId()))
            .findFirst());
  }

  private List<EndpointResolutionTarget> sinkTargets(Pipeline pipeline) {
    if (pipeline.getActions() == null) {
      return List.of();
    }
    var targets = new LinkedHashMap<String, EndpointResolutionTarget>();
    pipeline.getActions().stream()
        .filter(sink -> !DatasetSinkBinding.isDatasetSink(sink))
        .map(sink -> EndpointResolutionTarget.forSink(pipeline, sink))
        .filter(target -> target.sinkElementId() != null)
        .forEach(target -> targets.putIfAbsent(target.key(), target));
    return new ArrayList<>(targets.values());
  }

  /**
   * @return true if the extension service was asked
   */
  private boolean resolveIfNeeded(EndpointResolutionTarget target,
                                  EndpointResolutionResult previous,
                                  boolean force) {
    if (!force && !needsResolution(previous, target)) {
      return false;
    }
    store(resolve(target, previous), previous);
    return true;
  }

  boolean needsResolution(EndpointResolutionResult previous, EndpointResolutionTarget target) {
    if (previous == null || previous.getStatus() == EndpointResolutionStatus.FAILED) {
      return true;
    }
    return !Objects.equals(previous.getResourceRev(), target.resourceRev())
        || previous.getVersion() != target.version();
  }

  private EndpointResolutionResult resolve(EndpointResolutionTarget target,
                                           EndpointResolutionResult previous) {
    var now = clock.millis();
    var result = new EndpointResolutionResult();
    result.setElementId(target.key());
    result.setResourceType(target.type());
    result.setResourceId(target.resourceId());
    result.setSinkElementId(target.sinkElementId());
    result.setAppId(target.appId());
    result.setVersion(target.version());
    result.setResourceRev(target.resourceRev());
    result.setCheckedAt(now);

    try {
      var service = serviceSelector.selectService(
          target.appId(), target.serviceUrlProvider(), target.desiredServiceTags());
      var response = client.resolve(service, new EndpointResolutionRequest(
          target.type(), target.appId(), target.staticProperties()));

      if (response.isSupported()) {
        result.setStatus(EndpointResolutionStatus.OK);
        result.setEndpoints(response.getEndpoints() != null ? response.getEndpoints() : new ArrayList<>());
      } else {
        result.setStatus(EndpointResolutionStatus.UNSUPPORTED);
        result.setEndpoints(new ArrayList<>());
      }
      result.setResolvedAt(now);
    } catch (SpConfigurationException | NoServiceEndpointsAvailableException | IOException | RuntimeException e) {
      LOG.debug("Could not resolve endpoints of {} ({}): {}", target.key(), target.appId(), e.getMessage());
      result.setStatus(EndpointResolutionStatus.FAILED);
      result.setError(Objects.requireNonNullElse(e.getMessage(), e.getClass().getSimpleName()));
      result.setEndpoints(previous != null ? previous.getEndpoints() : new ArrayList<>());
      result.setResolvedAt(previous != null ? previous.getResolvedAt() : null);
    }
    return result;
  }

  private void store(EndpointResolutionResult result, EndpointResolutionResult previous) {
    if (previous == null) {
      resultStorage.persist(result);
    } else {
      result.setRev(previous.getRev());
      resultStorage.updateElement(result);
    }
  }

  private void deleteIfPresent(EndpointResolutionResult result) {
    if (result != null) {
      resultStorage.deleteElement(result);
    }
  }

  public record ReconciliationResult(int targets, int resolved, int removed) {
  }
}
