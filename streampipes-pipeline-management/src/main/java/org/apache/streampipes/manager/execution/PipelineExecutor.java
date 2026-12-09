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

package org.apache.streampipes.manager.execution;

import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.execution.task.PipelineExecutionTask;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineOperationStatus;
import org.apache.streampipes.resource.management.SpResourceManager;

import java.util.List;

public class PipelineExecutor {

  private final Pipeline pipeline;
  private final ExtensionServiceRequestManager requestManager;
  private final SpResourceManager resourceManager;

  public PipelineExecutor(Pipeline pipeline,
                          ExtensionServiceRequestManager requestManager,
                          SpResourceManager resourceManager) {
    this.pipeline = pipeline;
    this.requestManager = requestManager;
    this.resourceManager = resourceManager;
  }

  public PipelineOperationStatus startPipeline(String permissionResourceId) {
    return executeOperation(PipelineExecutionTaskFactory.makeStartPipelineTasks(
        pipeline, requestManager, resourceManager, permissionResourceId));
  }

  public PipelineOperationStatus stopPipeline(boolean forceStop, String permissionResourceId) {
    return executeOperation(PipelineExecutionTaskFactory.makeStopPipelineTasks(
        pipeline, forceStop, requestManager, resourceManager, permissionResourceId));
  }

  public PipelineOperationStatus startPipeline() {
    return executeOperation(PipelineExecutionTaskFactory.makeStartPipelineTasks(pipeline, requestManager, resourceManager));
  }

  public PipelineOperationStatus stopPipeline(boolean forceStop) {
    return executeOperation(PipelineExecutionTaskFactory
        .makeStopPipelineTasks(pipeline, forceStop, requestManager, resourceManager));
  }

  private PipelineOperationStatus executeOperation(List<PipelineExecutionTask> executionTasks) {
    var executionInfo = PipelineExecutionInfo.create(pipeline);
    executionTasks
        .forEach(task -> {
          if (task.shouldExecute(executionInfo)) {
            task.executeTask(pipeline, executionInfo);
          }
        });
    return executionInfo.getPipelineOperationStatus();
  }

}
