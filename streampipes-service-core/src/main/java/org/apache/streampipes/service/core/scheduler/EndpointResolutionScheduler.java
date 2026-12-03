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

package org.apache.streampipes.service.core.scheduler;

import org.apache.streampipes.manager.endpoint.EndpointResolutionDispatcher;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.time.Duration;

/**
 * Periodically reconciles stored endpoint resolution results with all adapters and pipelines.
 *
 * <p>Catches changes that bypass the save events (imports, migrations, templates) and extension
 * services that were unavailable earlier.</p>
 */
@Configuration
public class EndpointResolutionScheduler implements SchedulingConfigurer {

  static final Duration INITIAL_DELAY = Duration.ofSeconds(60);
  static final Duration INTERVAL = Duration.ofMinutes(15);

  private final EndpointResolutionDispatcher dispatcher;

  public EndpointResolutionScheduler(EndpointResolutionDispatcher dispatcher) {
    this.dispatcher = dispatcher;
  }

  @Override
  public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
    taskRegistrar.addFixedDelayTask(new FixedDelayTask(() -> dispatcher.reconcile(false), INTERVAL, INITIAL_DELAY));
  }
}
