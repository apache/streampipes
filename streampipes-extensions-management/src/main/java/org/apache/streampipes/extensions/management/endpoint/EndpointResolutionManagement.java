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

package org.apache.streampipes.extensions.management.endpoint;

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.extensions.api.runtime.SupportsEndpointResolution;
import org.apache.streampipes.extensions.management.init.DeclarersSingleton;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResponse;

import java.util.Objects;
import java.util.function.Function;

/**
 * Resolves the external endpoints of an adapter or data sink configuration by asking the
 * declarer, if it implements {@link SupportsEndpointResolution}.
 */
public class EndpointResolutionManagement {

  private final Function<String, Object> adapterLookup;
  private final Function<String, Object> dataSinkLookup;

  public EndpointResolutionManagement() {
    this(
        appId -> DeclarersSingleton.getInstance().getAdapterMap().get(appId),
        appId -> DeclarersSingleton.getInstance().getDataSinks().get(appId)
    );
  }

  public EndpointResolutionManagement(Function<String, Object> adapterLookup,
                                      Function<String, Object> dataSinkLookup) {
    this.adapterLookup = adapterLookup;
    this.dataSinkLookup = dataSinkLookup;
  }

  /**
   * Resolves the endpoints of the given configuration.
   *
   * @return a response with {@code supported=false} if the appId is unknown to this service or the
   *     declarer does not implement {@link SupportsEndpointResolution}
   * @throws IllegalArgumentException if the request lacks a model type or appId
   * @throws SpConfigurationException if the resolver fails, e.g. because the configuration is incomplete
   */
  public EndpointResolutionResponse resolve(EndpointResolutionRequest request) throws SpConfigurationException {
    if (request == null || request.getModelType() == null || isBlank(request.getAppId())) {
      throw new IllegalArgumentException("Endpoint resolution requests need a model type and an appId");
    }

    var declarer = switch (request.getModelType()) {
      case ADAPTER -> adapterLookup.apply(request.getAppId());
      case DATA_SINK -> dataSinkLookup.apply(request.getAppId());
    };

    if (!(declarer instanceof SupportsEndpointResolution resolver)) {
      return EndpointResolutionResponse.unsupported();
    }

    var extractor = new SecretRejectingStaticPropertyExtractor(
        request.getStaticProperties(),
        request.getInputStreams(),
        request.getAppId()
    );

    try {
      return EndpointResolutionResponse.of(resolver.resolveEndpoints(extractor));
    } catch (SpConfigurationException e) {
      throw e;
    } catch (RuntimeException e) {
      throw new SpConfigurationException(
          "Could not resolve endpoints for " + request.getAppId() + ": " + describe(e),
          e
      );
    }
  }

  private static String describe(RuntimeException e) {
    return Objects.requireNonNullElse(e.getMessage(), e.getClass().getSimpleName());
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
