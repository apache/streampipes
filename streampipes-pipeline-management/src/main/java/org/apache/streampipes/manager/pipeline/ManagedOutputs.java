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

package org.apache.streampipes.manager.pipeline;

import org.apache.streampipes.model.dataset.DatasetSinkBinding;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;

import java.util.List;

/** Producer-facing output contract. Graph structure and runtime identities stay on the server. */
public record ManagedOutputs(String revision, boolean running, boolean editable, List<Output> outputs) {

  public record Target(String key, String streamId, String name) {
  }

  public record Output(Target target, List<Sink> sinks) {
  }

  public record Sink(String id, DataSinkInvocation configuration, String datasetName, boolean running,
                     PipelineHealthStatus healthStatus, List<String> notifications) {
    static Sink from(Pipeline pipeline) {
      var sink = pipeline.getActions().getFirst();
      var datasetName = DatasetSinkBinding.isDatasetSink(sink)
          ? DatasetSinkBinding.getDatasetName(sink).orElse(null) : null;
      return new Sink(pipeline.getPipelineId(), sink, datasetName,
          pipeline.isRunning(), pipeline.getHealthStatus(), pipeline.getPipelineNotifications());
    }
  }
}
