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
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerErrorEnvelope;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerRequestEnvelope;
import org.apache.streampipes.model.extensions.transport.ExtensionServiceBrokerResponseEnvelope;
import org.apache.streampipes.model.runtime.RuntimeOptionsRequest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;

public final class RuntimeOptionsRequestSupport {

  private RuntimeOptionsRequestSupport() {
  }

  public static ExtensionServiceBrokerResponseEnvelope handle(ExtensionServiceBrokerRequestEnvelope request,
                                                              ObjectMapper objectMapper,
                                                              OptionsOperation operation)
      throws JsonProcessingException {
    RuntimeOptionsRequest options;
    try {
      options = objectMapper.readValue(request.getPayload(), RuntimeOptionsRequest.class);
    } catch (IOException e) {
      return ExtensionBrokerResponseFactory.badRequestInvalidPayload(
          request.getRequestId(),
          "Invalid runtime options request payload"
      );
    }

    try {
      return operation.handle(options);
    } catch (SpConfigurationException e) {
      return new ExtensionServiceBrokerResponseEnvelope(
          request.getRequestId(),
          ExtensionBrokerResponseFactory.HTTP_STATUS_BAD_REQUEST,
          objectMapper.writeValueAsString(e.toSerializable()),
          new ExtensionServiceBrokerErrorEnvelope(e.getClass().getSimpleName(), e.getMessage())
      );
    } catch (SpRuntimeException e) {
      return ExtensionBrokerResponseFactory.error(
          request.getRequestId(),
          ExtensionBrokerResponseFactory.HTTP_STATUS_INTERNAL_SERVER_ERROR,
          e
      );
    }
  }

  @FunctionalInterface
  public interface OptionsOperation {
    ExtensionServiceBrokerResponseEnvelope handle(RuntimeOptionsRequest request)
        throws JsonProcessingException, SpConfigurationException;
  }
}
