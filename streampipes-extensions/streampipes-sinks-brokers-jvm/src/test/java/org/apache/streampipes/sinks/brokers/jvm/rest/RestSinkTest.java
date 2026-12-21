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

package org.apache.streampipes.sinks.brokers.jvm.rest;

import org.apache.streampipes.extensions.api.extractor.IDataSinkParameterExtractor;
import org.apache.streampipes.extensions.api.pe.param.IDataSinkParameters;
import org.apache.streampipes.model.runtime.EventFactory;
import org.apache.streampipes.model.staticproperty.CollectionStaticProperty;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RestSinkTest {

  private final AtomicInteger requests = new AtomicInteger();
  private final RestSink sink = new RestSink();
  private HttpServer server;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void retriesServerErrorsUpToTheConfiguredLimitWithZeroDelay() {
    sendEvent(true, 2, 0, 503);

    assertEquals(2, requests.get());
  }

  @Test
  void retriesServerErrorsUpToTheConfiguredLimitWithDelay() {
    sendEvent(true, 2, 5, 503);

    assertEquals(2, requests.get());
  }

  @Test
  void sendsOnceWhenRetriesAreDisabled() {
    sendEvent(false, 2, 0, 503);

    assertEquals(1, requests.get());
  }

  @Test
  void stopsRetryingAfterSuccess() {
    sendEvent(true, 3, 0, 503, 200);

    assertEquals(2, requests.get());
  }

  @Test
  void doesNotRetryClientErrors() {
    sendEvent(true, 3, 0, 400);

    assertEquals(1, requests.get());
  }

  private void sendEvent(boolean retryEnabled, int maxRetries, int retryDelayMs, int... statusCodes) {
    server.createContext("/", exchange -> {
      try (exchange) {
        exchange.getRequestBody().readAllBytes();
        int index = Math.min(requests.getAndIncrement(), statusCodes.length - 1);
        exchange.sendResponseHeaders(statusCodes[index], -1);
      }
    });

    IDataSinkParameterExtractor extractor = mock(IDataSinkParameterExtractor.class);
    when(extractor.singleValueParameter(RestSink.URL_KEY, String.class))
        .thenReturn("http://127.0.0.1:" + server.getAddress().getPort());
    when(extractor.getStaticPropertyByName(RestSink.HEADER_COLLECTION)).thenReturn(new CollectionStaticProperty());
    when(extractor.slideToggleValue(RestSink.IS_RETRY_ENABLED_KEY)).thenReturn(retryEnabled);
    when(extractor.singleValueParameter(RestSink.RETRY_MAX_RETRIES_KEY, Integer.class)).thenReturn(maxRetries);
    when(extractor.singleValueParameter(RestSink.RETRY_DELAY_MS_KEY, Integer.class)).thenReturn(retryDelayMs);
    IDataSinkParameters parameters = mock(IDataSinkParameters.class);
    when(parameters.extractor()).thenReturn(extractor);

    sink.onPipelineStarted(parameters, null);
    sink.onEvent(EventFactory.fromMap(Map.of("temperature", 23)));
    sink.onPipelineStopped();
  }
}
