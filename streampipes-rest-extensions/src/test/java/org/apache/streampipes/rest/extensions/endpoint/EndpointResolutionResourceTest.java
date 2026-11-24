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

package org.apache.streampipes.rest.extensions.endpoint;

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.extensions.api.runtime.SupportsEndpointResolution;
import org.apache.streampipes.extensions.management.endpoint.EndpointResolutionManagement;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionModelType;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionRequest;
import org.apache.streampipes.model.topology.endpoint.EndpointResolutionResponse;
import org.apache.streampipes.model.topology.endpoint.ExternalEndpoint;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndpointResolutionResourceTest {

  private static final String OK_APP_ID = "org.apache.streampipes.test.ok";
  private static final String FAILING_APP_ID = "org.apache.streampipes.test.failing";

  private final SupportsEndpointResolution okResolver =
      extractor -> List.of(ExternalEndpoint.outbound("mqtt://broker:1883", "MQTT"));
  private final SupportsEndpointResolution failingResolver = extractor -> {
    throw new SpConfigurationException("Missing broker URL");
  };

  private final EndpointResolutionResource resource = new EndpointResolutionResource(
      new EndpointResolutionManagement(
          appId -> null,
          Map.<String, Object>of(OK_APP_ID, okResolver, FAILING_APP_ID, failingResolver)::get
      )
  );

  @Test
  void shouldReturnResolvedEndpoints() {
    var response = resource.resolveEndpoints(request(EndpointResolutionModelType.DATA_SINK, OK_APP_ID));

    assertEquals(HttpStatus.OK, response.getStatusCode());
    var body = assertInstanceOf(EndpointResolutionResponse.class, response.getBody());
    assertTrue(body.isSupported());
  }

  @Test
  void shouldReturnBadRequestForInvalidRequest() {
    var response = resource.resolveEndpoints(request(null, OK_APP_ID));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
  }

  @Test
  void shouldReturnBadRequestWithSerializableExceptionWhenResolverFails() {
    var response = resource.resolveEndpoints(request(EndpointResolutionModelType.DATA_SINK, FAILING_APP_ID));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    var body = assertInstanceOf(SpConfigurationException.class, response.getBody());
    assertEquals("Missing broker URL", body.getMessage());
  }

  private EndpointResolutionRequest request(EndpointResolutionModelType type, String appId) {
    return new EndpointResolutionRequest(type, appId, new ArrayList<>(), new ArrayList<>());
  }
}
