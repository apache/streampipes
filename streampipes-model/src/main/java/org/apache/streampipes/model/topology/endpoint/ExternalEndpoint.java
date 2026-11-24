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
import java.util.Objects;
import java.util.Optional;

/**
 * An external system an adapter reads from or a sink writes to, such as an OPC UA server or an MQTT broker.
 *
 * <p>Endpoints never contain secrets. The {@code uri} identifies the system (scheme, host, port, path);
 * topics, node ids and similar details belong in {@link #getAttributes()}.</p>
 */
@TsModel
public class ExternalEndpoint {

  private String uri;
  private String protocol;
  private EndpointDirection direction;
  private boolean inferred;
  private List<EndpointAttribute> attributes;

  public ExternalEndpoint() {
    this.attributes = new ArrayList<>();
  }

  public ExternalEndpoint(String uri, String protocol, EndpointDirection direction) {
    this();
    this.uri = uri;
    this.protocol = protocol;
    this.direction = direction;
  }

  public static ExternalEndpoint inbound(String uri, String protocol) {
    return new ExternalEndpoint(uri, protocol, EndpointDirection.INBOUND);
  }

  public static ExternalEndpoint outbound(String uri, String protocol) {
    return new ExternalEndpoint(uri, protocol, EndpointDirection.OUTBOUND);
  }

  /**
   * Adds an attribute. Attributes with a null or blank value are skipped.
   */
  public ExternalEndpoint withAttribute(String key, String label, String value) {
    if (value != null && !value.isBlank()) {
      this.attributes.add(new EndpointAttribute(key, label, value));
    }
    return this;
  }

  public Optional<String> attributeValue(String key) {
    return attributes.stream()
        .filter(a -> Objects.equals(a.getKey(), key))
        .map(EndpointAttribute::getValue)
        .findFirst();
  }

  public String getUri() {
    return uri;
  }

  public void setUri(String uri) {
    this.uri = uri;
  }

  public String getProtocol() {
    return protocol;
  }

  public void setProtocol(String protocol) {
    this.protocol = protocol;
  }

  public EndpointDirection getDirection() {
    return direction;
  }

  public void setDirection(EndpointDirection direction) {
    this.direction = direction;
  }

  /**
   * True when core derived the endpoint from generic configuration values instead of a connector resolver.
   */
  public boolean isInferred() {
    return inferred;
  }

  public void setInferred(boolean inferred) {
    this.inferred = inferred;
  }

  public List<EndpointAttribute> getAttributes() {
    return attributes;
  }

  public void setAttributes(List<EndpointAttribute> attributes) {
    this.attributes = attributes;
  }
}
