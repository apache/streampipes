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
import org.apache.streampipes.model.pipeline.PersistPipelineOwner;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.pipeline.PipelineHealthStatus;
import org.apache.streampipes.model.staticproperty.FreeTextStaticProperty;

import java.util.ArrayList;
import java.util.List;

/** Producer-facing output contract. Graph structure and runtime identities stay on the server. */
public record ManagedOutputs(String revision, boolean running, boolean editable, List<Output> outputs) {

  public record Producer(PersistPipelineOwner parent, String revision, boolean running, String permissionId,
                         List<Target> targets) {
  }

  public record Target(String key, String streamId, String name, boolean shared, boolean datasetRequired) {
    void validateChange(List<Pipeline> current, Change change) {
      // Allow existing sinks on shared streams to be detached one at a time.
      if (shared && change.operation() == Operation.REMOVE) {
        return;
      }
      var sinks = new ArrayList<DataSinkInvocation>();
      current.stream().filter(p -> !p.getPipelineId().equals(change.id()))
          .forEach(p -> sinks.add(p.getActions().getFirst()));
      if (change.configuration() != null) {
        sinks.add(change.configuration());
      }
      validate(sinks);
    }

    public void validate(List<DataSinkInvocation> sinks) {
      if (shared && !sinks.isEmpty()) {
        throw new IllegalArgumentException("Use an independent pipeline for a shared stream");
      }
      if (datasetRequired && sinks.stream().noneMatch(DatasetSinkBinding::isDatasetSink)) {
        throw new IllegalArgumentException("Configure a Dataset sink for " + key);
      }
    }
  }

  public record Output(Target target, List<Sink> sinks) {
  }

  public record Sink(String id, DataSinkInvocation configuration, String destination, boolean running,
                     PipelineHealthStatus healthStatus, List<String> notifications) {
    static Sink from(Pipeline pipeline) {
      var sink = pipeline.getActions().getFirst();
      var destination = DatasetSinkBinding.getDatasetName(sink).orElseGet(() -> sink.getStaticProperties().stream()
          .filter(p -> p instanceof FreeTextStaticProperty && "topic".equals(p.getInternalName()))
          .map(p -> ((FreeTextStaticProperty) p).getValue()).filter(value -> value != null && !value.isBlank())
          .findFirst().orElse(null));
      return new Sink(pipeline.getPipelineId(), sink, destination,
          pipeline.isRunning(), pipeline.getHealthStatus(), pipeline.getPipelineNotifications());
    }
  }

  public enum Operation {
    ADD, EDIT, REMOVE
  }

  public record Change(String revision, String key, Operation operation, String id, DataSinkInvocation configuration) {
  }
}
