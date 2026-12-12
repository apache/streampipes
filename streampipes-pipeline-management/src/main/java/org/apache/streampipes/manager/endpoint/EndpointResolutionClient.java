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

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequest;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestManager;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestTarget;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequestTargets;
import org.apache.streampipes.manager.api.extensions.ExtensionServiceRequests;
import org.apache.streampipes.model.extensions.svcdiscovery.SpServiceRegistration;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResponse;
import org.apache.streampipes.resource.management.SpResourceManager;
import org.apache.streampipes.serializers.json.JacksonSerializer;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.function.BiFunction;

/**
 * Asks an extension service which external endpoints an adapter or sink configuration connects to.
 *
 * <p>Extension services that predate endpoint resolution answer 404 (HTTP) or 501 (broker transport);
 * both are reported as unsupported so that mixed versions degrade gracefully.</p>
 */
public class EndpointResolutionClient {

  private static final int STATUS_OK = 200;
  private static final int STATUS_BAD_REQUEST = 400;
  private static final int STATUS_NOT_FOUND = 404;
  private static final int STATUS_NOT_IMPLEMENTED = 501;

  private final ExtensionServiceRequestManager requestManager;
  private final BiFunction<ExtensionServiceRequestTarget, String, ExtensionServiceRequest> requestFactory;
  private final ObjectMapper objectMapper;

  public EndpointResolutionClient(ExtensionServiceRequestManager requestManager,
                                  SpResourceManager resourceManager) {
    this(
        requestManager,
        (target, payload) -> ExtensionServiceRequests.endpointResolution(target, payload, resourceManager)
    );
  }

  public EndpointResolutionClient(ExtensionServiceRequestManager requestManager,
                                  BiFunction<ExtensionServiceRequestTarget, String, ExtensionServiceRequest>
                                      requestFactory) {
    this.requestManager = requestManager;
    this.requestFactory = requestFactory;
    this.objectMapper = JacksonSerializer.getObjectMapper();
  }

  /**
   * Sends the request to the given extension service.
   *
   * @throws SpConfigurationException if the extension rejected the configuration
   * @throws IOException if the service could not be reached or answered with an unexpected status
   */
  public EndpointResolutionResponse resolve(SpServiceRegistration service,
                                            EndpointResolutionRequest request)
      throws SpConfigurationException, IOException {
    var payload = objectMapper.writeValueAsString(request);
    var target = ExtensionServiceRequestTargets.endpointResolution(service);
    var result = requestManager.request(requestFactory.apply(target, payload));

    return switch (result.statusCode()) {
      case STATUS_OK -> objectMapper.readValue(result.responseBody(), EndpointResolutionResponse.class);
      case STATUS_NOT_FOUND, STATUS_NOT_IMPLEMENTED -> EndpointResolutionResponse.unsupported();
      case STATUS_BAD_REQUEST -> throw toConfigurationException(result.responseBody());
      default -> throw new IOException(
          "Endpoint resolution at service " + service.getSvcId() + " failed with status " + result.statusCode()
      );
    };
  }

  private SpConfigurationException toConfigurationException(String responseBody) {
    if (responseBody == null || responseBody.isBlank()) {
      return new SpConfigurationException("Endpoint resolution was rejected by the extension service");
    }
    try {
      var exception = objectMapper.readValue(responseBody, SpConfigurationException.class);
      return new SpConfigurationException(exception.getMessage(), exception.getCause());
    } catch (IOException e) {
      return new SpConfigurationException(responseBody);
    }
  }
}
