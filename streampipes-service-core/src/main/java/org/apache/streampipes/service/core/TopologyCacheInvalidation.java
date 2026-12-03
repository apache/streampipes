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

import org.apache.streampipes.manager.event.AdapterDeletedEvent;
import org.apache.streampipes.manager.event.AdapterSavedEvent;
import org.apache.streampipes.manager.event.PipelineDeletedEvent;
import org.apache.streampipes.manager.event.PipelineSavedEvent;
import org.apache.streampipes.resource.management.topology.TopologyService;

import org.springframework.context.event.EventListener;

/**
 * Drops the topology snapshot when an adapter or pipeline was saved or deleted, so the next topology
 * query shows the change without waiting for the snapshot to expire.
 */
public class TopologyCacheInvalidation {

  private final TopologyService topologyService;

  public TopologyCacheInvalidation(TopologyService topologyService) {
    this.topologyService = topologyService;
  }

  @EventListener
  public void onAdapterSaved(AdapterSavedEvent event) {
    topologyService.invalidate();
  }

  @EventListener
  public void onAdapterDeleted(AdapterDeletedEvent event) {
    topologyService.invalidate();
  }

  @EventListener
  public void onPipelineSaved(PipelineSavedEvent event) {
    topologyService.invalidate();
  }

  @EventListener
  public void onPipelineDeleted(PipelineDeletedEvent event) {
    topologyService.invalidate();
  }
}
