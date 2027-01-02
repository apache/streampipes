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

package org.apache.streampipes.nats.extensions.operation;

import org.apache.streampipes.commons.exceptions.SpConfigurationException;
import org.apache.streampipes.commons.exceptions.SpRuntimeException;
import org.apache.streampipes.extensions.management.connect.RuntimeResolvableManagement;
import org.apache.streampipes.extensions.management.pe.DataProcessorPipelineElementManagement;
import org.apache.streampipes.extensions.management.pe.DataSinkPipelineElementManagement;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerOperations;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerRequestEnvelope;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerTopics;
import org.apache.streampipes.model.runtime.RuntimeOptionsRequest;
import org.apache.streampipes.model.runtime.RuntimeOptionsResponse;
import org.apache.streampipes.nats.extensions.ExtensionBrokerOperationHandler;
import org.apache.streampipes.nats.extensions.ExtensionBrokerRequestContext;
import org.apache.streampipes.nats.extensions.operation.connect.RuntimeOptionsOperationHandler;
import org.apache.streampipes.nats.extensions.operation.pe.ContainerProvidedOptionsOperationHandler;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.apache.streampipes.nats.extensions.operation.ExtensionBrokerConstants.ADAPTER;
import static org.apache.streampipes.nats.extensions.operation.ExtensionBrokerConstants.DATA_PROCESSOR;
import static org.apache.streampipes.nats.extensions.operation.ExtensionBrokerConstants.DATA_SINK;
import static org.apache.streampipes.nats.extensions.operation.ExtensionBrokerConstants.DATA_STREAM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.fail;

class RuntimeOptionsHandlingTest {

  private static final String TOPIC_PREFIX = "sp.extensions.request";
  private static final String SERVICE = "org.apache.streampipes.extensions.demo";
  private static final String APP_ID = "org.apache.streampipes.options";
  private static final String REQUEST_ID = "broker-request";
  private static final String OPTIONS_ID = "options-request";
  private static final List<String> PROVIDERS = List.of(ADAPTER, DATA_PROCESSOR, DATA_SINK);

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void resolvesOptionsThroughTheSelectedProvider() throws Exception {
    for (String provider : PROVIDERS) {
      var called = new ArrayList<String>();
      var handler = handler(provider, (actualProvider, appId, options) -> {
        called.add(actualProvider);
        assertEquals(APP_ID, appId);
        assertEquals(OPTIONS_ID, options.getRequestId());
        return new RuntimeOptionsResponse(options, null);
      });

      var response = handler.handle(envelope(handler, validPayload()), context(provider));

      assertEquals(200, response.getStatusCode());
      assertEquals(REQUEST_ID, response.getRequestId());
      assertEquals(List.of(provider), called);
      assertNull(response.getError());
      assertEquals(OPTIONS_ID, objectMapper.readTree(response.getPayload()).path("requestId").asText());
    }
  }

  @Test
  void keepsConfigurationErrorDetails() throws Exception {
    for (String provider : PROVIDERS) {
      var handler = handler(provider, (source, appId, options) -> {
        throw new SpConfigurationException("Options unavailable", new IllegalArgumentException("Invalid selection"));
      });

      var response = handler.handle(envelope(handler, validPayload()), context(provider));
      var details = objectMapper.readTree(response.getPayload());

      assertEquals(400, response.getStatusCode());
      assertEquals(REQUEST_ID, response.getRequestId());
      assertEquals("SpConfigurationException", response.getError().getErrorType());
      assertEquals("Options unavailable", response.getError().getMessage());
      assertEquals("Options unavailable", details.path("message").asText());
      assertEquals("java.lang.IllegalArgumentException: Invalid selection",
          details.path("cause").path("message").asText());
    }
  }

  @Test
  void keepsRuntimeFailuresDistinctFromConfigurationErrors() throws Exception {
    for (String provider : PROVIDERS) {
      var handler = handler(provider, (source, appId, options) -> {
        throw new SpRuntimeException("Provider unavailable");
      });

      var response = handler.handle(envelope(handler, validPayload()), context(provider));

      assertEquals(500, response.getStatusCode());
      assertEquals(REQUEST_ID, response.getRequestId());
      assertEquals("SpRuntimeException", response.getError().getErrorType());
      assertEquals("Provider unavailable", response.getError().getMessage());
      assertNull(response.getPayload());
    }
  }

  @Test
  void doesNotCallAProviderForAnUnreadableOptionsRequest() throws Exception {
    for (String provider : PROVIDERS) {
      var handler = handler(provider, this::unexpectedLookup);
      var response = handler.handle(envelope(handler, "["), context(provider));

      assertEquals(400, response.getStatusCode());
      assertEquals(REQUEST_ID, response.getRequestId());
      assertEquals("InvalidPayload", response.getError().getErrorType());
      assertNull(response.getPayload());
    }
  }

  @Test
  void checksTheMissingPayloadBeforeDispatch() throws Exception {
    for (String provider : PROVIDERS) {
      var handler = handler(provider, this::unexpectedLookup);

      var response = handler.handle(envelope(handler, null), context(provider));

      assertEquals(400, response.getStatusCode());
      assertEquals("Missing runtime options request payload", response.getError().getMessage());
    }
  }

  @Test
  void rejectsAContainerProviderThatDoesNotSupportOptions() throws Exception {
    var handler = handler(DATA_STREAM, this::unexpectedLookup);

    var response = handler.handle(envelope(handler, validPayload()), context(DATA_STREAM));

    assertEquals(400, response.getStatusCode());
    assertEquals("InvalidTopic", response.getError().getErrorType());
  }

  private RuntimeOptionsResponse unexpectedLookup(String provider, String appId, RuntimeOptionsRequest options) {
    return fail("Unexpected lookup via " + provider);
  }

  private String validPayload() throws Exception {
    return objectMapper.writeValueAsString(new RuntimeOptionsRequest(OPTIONS_ID));
  }

  private ExtensionServiceBrokerRequestEnvelope envelope(ExtensionBrokerOperationHandler handler, String payload) {
    return new ExtensionServiceBrokerRequestEnvelope(REQUEST_ID, handler.operation(), payload, null);
  }

  private ExtensionBrokerRequestContext context(String provider) {
    var adapter = ADAPTER.equals(provider);
    var adapterOperation = ExtensionServiceBrokerOperations.RUNTIME_OPTIONS.firstTopicSegment();
    var containerOperation = ExtensionServiceBrokerOperations.CONTAINER_PROVIDED_OPTIONS.firstTopicSegment();
    var segments = adapter ? List.of(adapterOperation, APP_ID) : List.of(containerOperation, provider, APP_ID);
    return new ExtensionBrokerRequestContext(
        ExtensionServiceBrokerTopics.serviceTopic(TOPIC_PREFIX, SERVICE, segments),
        ExtensionServiceBrokerTopics.serviceTopic(TOPIC_PREFIX, SERVICE, List.of())
    );
  }

  private ExtensionBrokerOperationHandler handler(String provider, Lookup lookup) {
    if (ADAPTER.equals(provider)) {
      return new RuntimeOptionsOperationHandler(objectMapper, new RuntimeResolvableManagement() {
        @Override
        public RuntimeOptionsResponse fetchConfigurations(String appId, RuntimeOptionsRequest request)
            throws SpConfigurationException {
          return lookup.resolve(ADAPTER, appId, request);
        }
      });
    }
    return new ContainerProvidedOptionsOperationHandler(objectMapper, new DataProcessorPipelineElementManagement() {
      @Override
      public RuntimeOptionsResponse fetchConfigurations(String appId, RuntimeOptionsRequest request)
          throws SpConfigurationException {
        return lookup.resolve(DATA_PROCESSOR, appId, request);
      }
    }, new DataSinkPipelineElementManagement() {
      @Override
      public RuntimeOptionsResponse fetchConfigurations(String appId, RuntimeOptionsRequest request)
          throws SpConfigurationException {
        return lookup.resolve(DATA_SINK, appId, request);
      }
    });
  }

  @FunctionalInterface
  private interface Lookup {
    RuntimeOptionsResponse resolve(String provider, String appId, RuntimeOptionsRequest request)
        throws SpConfigurationException;
  }
}
