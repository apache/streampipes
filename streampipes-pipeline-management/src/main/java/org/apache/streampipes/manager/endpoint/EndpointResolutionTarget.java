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

import org.apache.streampipes.model.connect.adapter.AdapterDescription;
import org.apache.streampipes.model.graph.DataSinkInvocation;
import org.apache.streampipes.model.pipeline.Pipeline;
import org.apache.streampipes.model.staticproperty.StaticProperty;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResult;
import org.apache.streampipes.svcdiscovery.api.model.SpServiceUrlProvider;

import java.util.List;
import java.util.Objects;

/**
 * An adapter or a sink of a pipeline whose endpoints are resolved.
 */
public record EndpointResolutionTarget(String key,
                                       EndpointResolutionModelType type,
                                       String resourceId,
                                       String sinkElementId,
                                       String resourceRev,
                                       String appId,
                                       int version,
                                       List<StaticProperty> staticProperties) {

  public static EndpointResolutionTarget forAdapter(AdapterDescription adapter) {
    return new EndpointResolutionTarget(
        EndpointResolutionResult.adapterKey(adapter.getElementId()),
        EndpointResolutionModelType.ADAPTER,
        adapter.getElementId(),
        null,
        adapter.getRev(),
        adapter.getAppId(),
        adapter.getVersion(),
        adapter.getConfig()
    );
  }

  public static EndpointResolutionTarget forSink(Pipeline pipeline, DataSinkInvocation sink) {
    var sinkElementId = Objects.requireNonNullElse(sink.getElementId(), sink.getDom());
    return new EndpointResolutionTarget(
        EndpointResolutionResult.sinkKey(pipeline.getElementId(), sinkElementId),
        EndpointResolutionModelType.DATA_SINK,
        pipeline.getElementId(),
        sinkElementId,
        pipeline.getRev(),
        sink.getAppId(),
        sink.getVersion(),
        sink.getStaticProperties()
    );
  }

  public SpServiceUrlProvider serviceUrlProvider() {
    return type == EndpointResolutionModelType.ADAPTER ? SpServiceUrlProvider.ADAPTER : SpServiceUrlProvider.DATA_SINK;
  }
}
