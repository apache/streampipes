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

package org.apache.streampipes.health.monitoring;

import org.apache.streampipes.health.monitoring.utils.HealthCheckUtils;
import org.apache.streampipes.model.health.ExtensionInstanceHealth;
import org.apache.streampipes.model.pipeline.PersistPipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** One instance per health check cycle, sharing extension observations across producers. */
public class PersistPipelineHealthCheck {
  private final Map<String, Optional<ExtensionInstanceHealth>> services;
  private final Function<String, Optional<ExtensionInstanceHealth>> probe;

  public PersistPipelineHealthCheck(Map<String, ExtensionInstanceHealth> observations,
                                    Function<String, Optional<ExtensionInstanceHealth>> probe) {
    this.services = new HashMap<>();
    observations.forEach((id, health) -> services.put(id, Optional.of(health)));
    this.probe = probe;
  }

  public boolean markMissingSinksStopped(List<PersistPipeline> pipelines) {
    boolean missing = false;
    for (var pipeline : pipelines) {
      if (pipeline.isRunning()) {
        var sink = pipeline.getActions().getFirst();
        var health = services.computeIfAbsent(sink.getSelectedServiceId(), probe);
        if (health.isPresent() && !health.get().runningPipelineElementInstanceIds()
            .contains(HealthCheckUtils.extractInstanceId(sink))) {
          pipeline.setRunning(false);
          missing = true;
        }
      } else if (pipeline.getHealthStatus() == PipelineHealthStatus.FAILURE) {
        missing = true;
      }
    }
    return missing;
  }

  public boolean update(List<PersistPipeline> pipelines) {
    boolean changed = false;
    for (var pipeline : pipelines) {
      if (!pipeline.isRunning()) {
        continue;
      }
      var sink = pipeline.getActions().getFirst();
      var health = services.computeIfAbsent(sink.getSelectedServiceId(), probe);
      var errors = health.isEmpty() ? List.of("Cannot reach the extension running " + sink.getName())
          : health.get().runningPipelineElementInstanceIds().contains(HealthCheckUtils.extractInstanceId(sink))
              ? List.<String>of() : List.of("Output sink is missing from its extension: " + sink.getName());
      var status = errors.isEmpty() ? PipelineHealthStatus.OK : PipelineHealthStatus.FAILURE;
      if (pipeline.getHealthStatus() != status || !errors.equals(pipeline.getPipelineNotifications())) {
        pipeline.setHealthStatus(status);
        pipeline.setPipelineNotifications(errors);
        changed = true;
      }
    }
    return changed;
  }
}
