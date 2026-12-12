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

package org.apache.streampipes.model.topology.endpoint;

import org.apache.streampipes.model.shared.annotation.TsModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of an endpoint resolution request.
 *
 * <p>{@code supported} is false when the extension does not implement endpoint resolution
 * or the extension service does not know the requested appId.</p>
 */
@TsModel
public class EndpointResolutionResponse {

  private boolean supported;
  private List<ExternalEndpoint> endpoints;

  public EndpointResolutionResponse() {
    this.endpoints = new ArrayList<>();
  }

  public EndpointResolutionResponse(boolean supported, List<ExternalEndpoint> endpoints) {
    this.supported = supported;
    this.endpoints = endpoints;
  }

  public static EndpointResolutionResponse unsupported() {
    return new EndpointResolutionResponse(false, new ArrayList<>());
  }

  public static EndpointResolutionResponse of(List<ExternalEndpoint> endpoints) {
    return new EndpointResolutionResponse(true, endpoints == null ? new ArrayList<>() : new ArrayList<>(endpoints));
  }

  public boolean isSupported() {
    return supported;
  }

  public void setSupported(boolean supported) {
    this.supported = supported;
  }

  public List<ExternalEndpoint> getEndpoints() {
    return endpoints;
  }

  public void setEndpoints(List<ExternalEndpoint> endpoints) {
    this.endpoints = endpoints;
  }
}
